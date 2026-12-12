package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.puedeVolverDuranteOperacion
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * Un origen posible de una entrada física no comercial.
 *
 * @param tipo Código canónico que entiende la puerta de guardado.
 * @param titulo Nombre visible para la persona.
 * @param descripcion Explicación breve cuando hace falta.
 * @param icono Icono del origen.
 */
data class MotivoEntradaItem(
    val tipo: String,
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector
)

/**
 * Orígenes oficiales de una entrada física sin factura.
 */
internal val MOTIVOS_ENTRADA = listOf(
    MotivoEntradaItem(
        tipo = "INVENTARIO_INICIAL",
        titulo = "Ya estaba en tienda",
        descripcion = "Conteo físico · con costo",
        icono = Icons.Outlined.Inventory2
    ),
    MotivoEntradaItem(
        tipo = "MUESTRA",
        titulo = "Muestra gratis",
        descripcion = "Promoción · sin costo",
        icono = Icons.Outlined.Info
    ),
    MotivoEntradaItem(
        tipo = "DONACION",
        titulo = "Regalo / extra",
        descripcion = "Bonificación · sin costo",
        icono = Icons.Outlined.Star
    )
)

/**
 * Detecta si el número de lote escrito coincide con un lote ya valorizado o
 * comercial (tiene factura formal o costo registrado).
 *
 * @param loteBase Número escrito por la persona.
 * @param lotesExistentes Lotes reales de la ficha.
 * @return El lote en conflicto, o nulo si se puede usar.
 */
internal fun obtenerLoteComercialConflicto(
    loteBase: String,
    lotesExistentes: Map<String, LoteProducto>
): LoteProducto? {
    val buscado = loteBase.trim().uppercase()
    if (buscado.isBlank()) return null
    return lotesExistentes.values.firstOrNull { lote ->
        lote.numero.trim().uppercase() == buscado && (
            (lote.nroFactura.isNotBlank() && ProductoParser.esFacturaFormal(lote.nroFactura)) ||
                lote.costoCompraUnitario > 0.0 ||
                lote.costoUltimoIngreso > 0.0
            )
    }
}

/**
 * Busca un lote por su número, ignorando mayúsculas y espacios.
 *
 * Es la regla única para saber si el número escrito ya existe: si existe, la
 * entrada se suma a ese lote y se conserva su vencimiento; si no existe, se
 * crea uno nuevo. Nunca se duplica un lote por escribir "lot-1" y "LOT-1".
 *
 * @param numero Número escrito por la persona.
 * @param lotes Lotes reales de la ficha.
 * @return El lote existente, o nulo si el número es nuevo.
 */
internal fun buscarLotePorNumero(
    numero: String,
    lotes: Map<String, LoteProducto>
): LoteProducto? {
    val buscado = numero.trim().uppercase()
    if (buscado.isBlank()) return null
    return lotes.values.firstOrNull { it.numero.trim().uppercase() == buscado }
}

/**
 * Genera una sugerencia de lote no comercial garantizando que NO exista en
 * [lotesExistentes].
 *
 * @param loteBase Prefijo escrito por la persona.
 * @param lotesExistentes Lotes reales de la ficha.
 * @return Número de lote libre y trazable.
 */
internal fun sugerirLoteNoComercialUnico(
    loteBase: String,
    lotesExistentes: Map<String, LoteProducto>
): String {
    val base = loteBase.trim().uppercase().ifBlank { "LOTE" }
    val existentesNorm = lotesExistentes.values.map { it.numero.trim().uppercase() }.toSet()
    val candidatos = sequence {
        yield("${base}-MUESTRA")
        yield("${base}-M")
        var i = 2
        while (true) {
            yield("${base}-M$i")
            i++
        }
    }
    return candidatos.first { it !in existentesNorm }
}

/**
 * Pantalla de ingreso de stock no comercial con flujo simple y guiado en 3 pasos
 * (66% flujo guiado / 34% resumen en vivo) para tablet horizontal.
 *
 * La persona avanza por Cantidad, Vencimiento y Precio mientras ve en tiempo
 * real cómo quedará su stock y puede guardar directamente cuando los datos están
 * completos. Mantiene todas las validaciones reales de Farmadon (lotes comerciales,
 * fechas futuras, presentaciones reales y puerta canónica).
 *
 * @param producto Ficha viva del producto.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param mensajeError Causa real del último fallo.
 * @param reintentoDisponible Verdadero si reintentar es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo exige cerrar.
 * @param exito Verdadero cuando la nube ya confirmó el ingreso.
 * @param onRegistrarEntrada Guardado canónico de la entrada.
 * @param onReintentar Repite el último intento con su misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onCerrarRegistro Vuelve a la ficha.
 * @param modifier Modificador del panel.
 */
@Composable
fun PanelEntradaStock(
    producto: MoldeProductos,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    onRegistrarEntrada: (lote: String, vencimiento: String, cantidad: Double, tipo: String, motivo: String, costo: Double) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    exito: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val stockActual = producto.stockDisponibleFisico
    val loteInicial = ""
    val vencimientoInicial = ""
    val motivoInicial = MOTIVOS_ENTRADA.first()
    val capturaInicial = remember(producto.indice, lenguaje) {
        CapturaPresentaciones.de(lenguaje, incluirSoloConteo = false).conCantidad(0, 1.0)
    }

    var origenConfirmadoSinProveedor by remember(producto.indice) { mutableStateOf(false) }
    var eligioCompraProveedor by remember(producto.indice) { mutableStateOf(false) }
    var pasoActual by remember(producto.indice) { mutableIntStateOf(1) }
    var motivoSeleccionado by remember(producto.indice) { mutableStateOf<MotivoEntradaItem?>(motivoInicial) }
    var loteNumero by remember(producto.indice) { mutableStateOf(loteInicial) }
    var vencimiento by remember(producto.indice) { mutableStateOf(vencimientoInicial) }
    var captura by remember(producto.indice) { mutableStateOf(capturaInicial) }
    var nota by remember(producto.indice) { mutableStateOf("") }
    var indicePresentacionSeleccionado by remember(producto.indice) { mutableIntStateOf(0) }
    var pedirConfirmacionDescarte by remember { mutableStateOf(false) }

    val costoInicial = remember(producto.indice, producto.precioCompra, producto.lotes) {
        val precioDeCompra = producto.precioCompra.takeIf { it > 0.0 }
        val referencia = CostoRealLote.calcularCostoReferenciaProducto(producto.lotes.values)
        val valor = precioDeCompra ?: referencia
        if (valor > 0.0) String.format(Locale.US, "%.2f", valor) else ""
    }
    var costoTexto by remember(producto.indice) { mutableStateOf(costoInicial) }

    val loteLimpio = loteNumero.trim().uppercase()
    val loteConflicto = remember(loteLimpio, producto.lotes) {
        obtenerLoteComercialConflicto(loteLimpio, producto.lotes)
    }
    val sugerenciaUnica = remember(loteConflicto, loteLimpio, producto.lotes) {
        if (loteConflicto != null) sugerirLoteNoComercialUnico(loteLimpio, producto.lotes) else ""
    }
    val loteExistenteNoComercial = remember(loteLimpio, producto.lotes, loteConflicto) {
        if (loteConflicto == null) {
            buscarLotePorNumero(loteLimpio, producto.lotes)
        } else {
            null
        }
    }
    val fechaEsperadaLote = remember(loteExistenteNoComercial) {
        loteExistenteNoComercial?.vencimiento?.let { FechaVencimientoHelper.normalizar(it) } ?: ""
    }

    LaunchedEffect(loteExistenteNoComercial) {
        if (loteExistenteNoComercial != null && vencimiento.isBlank() && fechaEsperadaLote.isNotBlank()) {
            vencimiento = fechaEsperadaLote
        }
    }

    val vencimientoNormalizado = remember(vencimiento) {
        FechaVencimientoHelper.normalizar(vencimiento.trim())
    }
    val diasVencimiento = remember(vencimientoNormalizado) {
        vencimientoNormalizado?.let { FechaVencimientoHelper.diasHastaVencer(it) }
    }
    val vencimientoValido = diasVencimiento != null && diasVencimiento > 0
    val fechaCoincideLoteExistente = remember(vencimientoNormalizado, fechaEsperadaLote) {
        if (fechaEsperadaLote.isBlank() || vencimientoNormalizado == null) true
        else vencimientoNormalizado == fechaEsperadaLote
    }

    val esInventarioEnAnaquel = motivoSeleccionado?.tipo == "INVENTARIO_INICIAL"
    val costoUnitario = if (esInventarioEnAnaquel) {
        costoTexto.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    } else {
        0.0
    }
    val costoValido = !esInventarioEnAnaquel ||
        costoTexto.isBlank() ||
        (costoTexto.trim().replace(',', '.').toDoubleOrNull()?.let { it >= 0.0 } == true)
    val costoTotal = costoUnitario * captura.totalCajas

    val puedeGuardar = motivoSeleccionado != null &&
        loteLimpio.isNotBlank() &&
        loteConflicto == null &&
        fechaCoincideLoteExistente &&
        vencimientoValido &&
        captura.hayCaptura &&
        costoValido &&
        !procesando

    val hayCambiosPendientes = motivoSeleccionado?.tipo != motivoInicial.tipo ||
        loteNumero != loteInicial ||
        vencimiento != vencimientoInicial ||
        captura.totalCajas != capturaInicial.totalCajas ||
        nota.isNotBlank() ||
        costoTexto != costoInicial

    val cerrar: () -> Unit = {
        when {
            !puedeVolverDuranteOperacion(procesando, exito) -> Unit
            hayCambiosPendientes -> pedirConfirmacionDescarte = true
            else -> onCerrarRegistro()
        }
    }

    var exitoConfirmado by remember { mutableStateOf(false) }
    LaunchedEffect(exito) {
        if (exito) {
            exitoConfirmado = true
            kotlinx.coroutines.delay(1200)
            exitoConfirmado = false
            onCerrarRegistro()
        } else if (exitoConfirmado && !procesando) {
            exitoConfirmado = false
            onCerrarRegistro()
        }
    }

    val ejecutarGuardado: () -> Unit = {
        motivoSeleccionado?.let { motivo ->
            if (puedeGuardar) {
                val justificacion = if (nota.trim().isNotBlank()) {
                    "${motivo.titulo}: ${nota.trim()}"
                } else {
                    "${motivo.titulo} (ingreso físico directo)"
                }
                onRegistrarEntrada(
                    loteLimpio,
                    vencimientoNormalizado ?: vencimiento.trim(),
                    captura.totalCajas,
                    motivo.tipo,
                    justificacion,
                    costoUnitario
                )
            }
        }
    }

    val generarLoteUnico: () -> Unit = {
        val cal = Calendar.getInstance()
        val anio = cal.get(Calendar.YEAR) % 100
        val mes = cal.get(Calendar.MONTH) + 1
        var candidato: String
        var intentos = 0
        do {
            val sufijo = Random.nextInt(100, 999)
            candidato = String.format(Locale.US, "L%02d%02d-%d", anio, mes, sufijo)
            intentos++
        } while (buscarLotePorNumero(candidato, producto.lotes) != null && intentos < 25)
        loteNumero = candidato
    }

    val indice = indicePresentacionSeleccionado.coerceIn(
        0, (captura.filas.size - 1).coerceAtLeast(0)
    )
    val filaActiva = captura.filas.getOrNull(indice)
    val textoActivo = filaActiva?.let { captura.textoValor(indice) } ?: "0"
    val cantidadActiva = textoActivo.toDoubleOrNull() ?: 0.0

    val resumenPresentacion = buildString {
        append(lenguaje.empaqueMaster)
        if (lenguaje.contenidoMaster > 1.0) {
            val cont = if (lenguaje.contenidoMaster % 1.0 == 0.0) {
                lenguaje.contenidoMaster.toLong().toString()
            } else {
                lenguaje.contenidoMaster.toString()
            }
            val unidadPlural = FormatoCantidadInventario.pluralizarUnidad(lenguaje.unidadBase).lowercase()
            append(" × $cont $unidadPlural")
        }
    }

    val desgloseTotal = if (captura.hayCaptura) {
        "${captura.textoCaptura()} = ${formatearBase(captura.totalCajas, lenguaje)}"
    } else {
        "Toca + o escribe la cantidad"
    }

    val etiquetaGuardarDirecto = if (captura.hayCaptura) {
        "Guardar ${captura.textoCaptura()}"
    } else {
        "Guardar en inventario"
    }

    val resumenCantidadYUso = buildString {
        append(if (captura.hayCaptura) captura.textoCaptura() else "Sin cantidad")
        motivoSeleccionado?.let {
            append(" · ")
            append(it.titulo)
        }
        append(" · Sin proveedor")
    }

    val resumenVencimientoYLote = buildString {
        append(
            if (vencimientoNormalizado != null) formatearFechaCorta(vencimientoNormalizado)
            else "Sin fecha"
        )
        append(" · ")
        append(if (loteLimpio.isNotBlank()) "Lote $loteLimpio" else "Sin lote")
    }

    val resumenCosto = if (!esInventarioEnAnaquel) {
        "Sin costo (${motivoSeleccionado?.titulo ?: "Muestra"})"
    } else if (costoTotal > 0.0) {
        MonedaHelper.formatear(costoTotal)
    } else {
        "Sin costo (${MonedaHelper.formatear(0.0)})"
    }

    Dialog(
        onDismissRequest = cerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = puedeVolverDuranteOperacion(procesando, exito),
            dismissOnClickOutside = false
        )
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                modifier = modifier.fillMaxSize(),
                color = EstiloApple.fondoAgrupado
            ) {
                var bufferPistola by remember { mutableStateOf("") }
                var ultimoTecladoMs by remember { mutableStateOf(0L) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { keyEvent ->
                            if (pasoActual != 3 || !origenConfirmadoSinProveedor || procesando) {
                                return@onPreviewKeyEvent false
                            }
                            if (keyEvent.type != KeyEventType.KeyDown) {
                                return@onPreviewKeyEvent false
                            }
                            val k = keyEvent.key
                            if (k == Key.Enter || k == Key.NumPadEnter) {
                                val escaneado = bufferPistola.trim().uppercase()
                                bufferPistola = ""
                                if (escaneado.isNotBlank()) {
                                    loteNumero = escaneado
                                }
                                return@onPreviewKeyEvent true
                            }
                            val cp = keyEvent.nativeKeyEvent.unicodeChar
                            if (cp >= 32) {
                                val ch = cp.toChar()
                                if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '/') {
                                    val ahora = System.currentTimeMillis()
                                    if (ahora - ultimoTecladoMs > 350L) {
                                        bufferPistola = ""
                                    }
                                    ultimoTecladoMs = ahora
                                    bufferPistola += ch
                                }
                            }
                            false
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        BarraSuperiorEntradaStock(
                            nombreProducto = producto.nombre,
                            stockActual = stockActual,
                            stockMinimo = producto.stockMinimoBase,
                            codigoBarras = producto.codigo,
                            resumenPresentacion = resumenPresentacion,
                            procesando = procesando,
                            onVolver = cerrar
                        )

                        mensajeError?.let { err ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 8.dp)
                            ) {
                                AvisoErrorAjuste(
                                    mensaje = err,
                                    reintentoDisponible = reintentoDisponible,
                                    errorRequiereReabrir = errorRequiereReabrir,
                                    puedeElegirOtroLote = false,
                                    procesando = procesando,
                                    onReintentar = onReintentar,
                                    onCorregir = onCorregir,
                                    onElegirOtroLote = {},
                                    onCerrar = onCerrarRegistro
                                )
                            }
                        }

                        if (!origenConfirmadoSinProveedor) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = EstiloApple.fondoTarjeta,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(28.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text(
                                            text = "¿De dónde viene este stock?",
                                            style = EstiloApple.tituloSeccion.copy(
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EstiloApple.textoTitulo
                                        )
                                        Text(
                                            text = "Así evitamos mezclar compras con factura y conteos físicos:",
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                            color = FDColors.TextSecondary
                                        )

                                        Surface(
                                            color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { eligioCompraProveedor = true }
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                                        contentDescription = null,
                                                        tint = FDColors.TextPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "Lo compré a un proveedor (con factura)",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            ),
                                                            color = FDColors.TextPrimary
                                                        )
                                                        Text(
                                                            text = "Registra proveedor, factura, deuda y futuros reclamos",
                                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                                androidx.compose.material3.HorizontalDivider(
                                                    color = EstiloApple.bordeTarjeta,
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = 47.dp)
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            eligioCompraProveedor = false
                                                            motivoSeleccionado = MOTIVOS_ENTRADA.first()
                                                            origenConfirmadoSinProveedor = true
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Inventory2,
                                                        contentDescription = null,
                                                        tint = FDColors.TextPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "Ya estaba en tienda / conteo físico",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            ),
                                                            color = FDColors.TextPrimary
                                                        )
                                                        Text(
                                                            text = "Conteo de estantería o inventario inicial (con costo)",
                                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                                androidx.compose.material3.HorizontalDivider(
                                                    color = EstiloApple.bordeTarjeta,
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = 47.dp)
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            eligioCompraProveedor = false
                                                            motivoSeleccionado = MOTIVOS_ENTRADA.getOrElse(1) { MOTIVOS_ENTRADA.first() }
                                                            origenConfirmadoSinProveedor = true
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Star,
                                                        contentDescription = null,
                                                        tint = FDColors.TextPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "Muestra médica o regalo sin costo",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            ),
                                                            color = FDColors.TextPrimary
                                                        )
                                                        Text(
                                                            text = "Promoción o bonificación (entra con costo S/ 0)",
                                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (eligioCompraProveedor) {
                                            Surface(
                                                color = EstiloApple.fondoPista,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Info,
                                                        contentDescription = null,
                                                        tint = EstiloApple.acento,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "Las compras con factura se registran desde el módulo Compras en el menú izquierdo para guardar el proveedor, la factura y poder reclamar si algo llega mal.",
                                                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                                        color = FDColors.TextPrimary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla(
                                                        texto = "Entendido",
                                                        onClick = onCerrarRegistro,
                                                        principal = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                        // Workspace 66% / 34% — sin scroll vertical, aireado
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            // Panel izquierdo (66%): Flujo guiado de 3 pasos
                            Surface(
                                modifier = Modifier
                                    .weight(0.66f)
                                    .fillMaxHeight()
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = RoundedCornerShape(28.dp),
                                        ambientColor = EstiloApple.sombraPanel,
                                        spotColor = EstiloApple.sombraPanel
                                    ),
                                shape = RoundedCornerShape(28.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 28.dp, vertical = 24.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val totalPasosEntrada = if (esInventarioEnAnaquel) 4 else 3
                                    val puedeAvanzarPasoActual = when (pasoActual) {
                                        1 -> captura.hayCaptura
                                        2 -> vencimientoValido
                                        3 -> loteLimpio.isNotBlank() && loteConflicto == null && fechaCoincideLoteExistente
                                        else -> puedeGuardar
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (pasoActual > 1) {
                                            Surface(
                                                color = EstiloApple.fondoPista,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable(enabled = !procesando) {
                                                        pasoActual = (pasoActual - 1).coerceAtLeast(1)
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "←",
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = FDColors.TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = when (pasoActual) {
                                                1 -> "Paso 1 · Ingresar cantidad"
                                                2 -> "Paso 2 · Vencimiento"
                                                3 -> "Paso 3 · Código de lote"
                                                else -> "Paso 4 · Costo"
                                            },
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = FDColors.TextSecondary
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (pasoActual) {
                                            1 -> Paso1CantidadEntrada(
                                                captura = captura,
                                                indiceSeleccionado = indice,
                                                filaActiva = filaActiva,
                                                valorTexto = textoActivo,
                                                desgloseTotal = desgloseTotal,
                                                motivoSeleccionado = motivoSeleccionado,
                                                habilitado = !procesando,
                                                puedeRestar = cantidadActiva > 0.0001,
                                                puedeReiniciar = cantidadActiva > 1.0001,
                                                onMenos = { captura = captura.ajustar(indice, -1.0) },
                                                onMas = { captura = captura.ajustar(indice, 1.0) },
                                                onIncrementoRapido = { salto ->
                                                    captura = captura.ajustar(indice, salto)
                                                },
                                                onReiniciar = {
                                                    captura = captura.conCantidad(indice, 1.0)
                                                },
                                                onValorEdicion = { valor ->
                                                    captura = captura.conCantidad(indice, valor)
                                                },
                                                onSeleccionarUnidad = { nuevoIndice ->
                                                    if (nuevoIndice != indicePresentacionSeleccionado) {
                                                        val cantPreservar = cantidadActiva.takeIf { it > 0.0001 } ?: 1.0
                                                        indicePresentacionSeleccionado = nuevoIndice
                                                        captura = CapturaPresentaciones.de(lenguaje, incluirSoloConteo = false)
                                                            .conCantidad(nuevoIndice, cantPreservar)
                                                    }
                                                },
                                                onSeleccionarMotivo = { motivo ->
                                                    motivoSeleccionado = motivo
                                                    if (motivo.tipo == "INVENTARIO_INICIAL" &&
                                                        costoTexto.isBlank() &&
                                                        producto.precioCompra > 0.0
                                                    ) {
                                                        costoTexto = String.format(Locale.US, "%.2f", producto.precioCompra)
                                                    }
                                                }
                                            )

                                            2 -> Paso2VencimientoEntrada(
                                                vencimiento = vencimiento,
                                                diasVencimiento = diasVencimiento,
                                                onVencimientoChange = { vencimiento = it },
                                                habilitado = !procesando
                                            )

                                            3 -> Paso3LoteEntrada(
                                                loteNumero = loteNumero,
                                                onLoteChange = { loteNumero = it.uppercase() },
                                                onGenerarLote = generarLoteUnico,
                                                habilitado = !procesando,
                                                avisoLote = {
                                                    when {
                                                        loteConflicto != null -> AvisoLoteComercialEntrada(
                                                            sugerencia = sugerenciaUnica,
                                                            onUsarSugerencia = { loteNumero = sugerenciaUnica }
                                                        )
                                                        loteExistenteNoComercial != null && !fechaCoincideLoteExistente ->
                                                            AvisoFechaDistintaEntrada(
                                                                lote = loteLimpio,
                                                                fechaEsperada = fechaEsperadaLote,
                                                                onUsarFecha = { vencimiento = fechaEsperadaLote }
                                                            )
                                                        loteExistenteNoComercial != null -> AvisoNotaStock(
                                                            texto = "Lote existente: se suman unidades y se conserva su vencimiento.",
                                                            icono = Icons.Outlined.CheckCircle,
                                                            colorIcono = EstiloApple.verde
                                                        )
                                                    }
                                                }
                                            )

                                            else -> Paso3PrecioYNotaEntrada(
                                                esInventarioEnAnaquel = esInventarioEnAnaquel,
                                                motivoTitulo = motivoSeleccionado?.titulo,
                                                unidadEtiqueta = filaActiva?.etiqueta ?: lenguaje.empaqueMaster,
                                                costoTexto = costoTexto,
                                                costoUnitario = costoUnitario,
                                                costoTotal = costoTotal,
                                                costoValido = costoValido,
                                                nota = nota,
                                                habilitado = !procesando,
                                                onCostoChange = { costoTexto = it },
                                                onNotaChange = { nota = it }
                                            )
                                        }
                                    }
                                }
                            }

                            // Panel derecho (34%): Resumen en vivo tranquilizador
                            Surface(
                                modifier = Modifier
                                    .weight(0.34f)
                                    .fillMaxHeight()
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = RoundedCornerShape(28.dp),
                                        ambientColor = EstiloApple.sombraPanel,
                                        spotColor = EstiloApple.sombraPanel
                                    ),
                                shape = RoundedCornerShape(28.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp, vertical = 24.dp)
                                ) {
                                    val totalPasosDer = if (esInventarioEnAnaquel) 4 else 3
                                    val puedeAvanzarDer = when (pasoActual) {
                                        1 -> captura.hayCaptura
                                        2 -> vencimientoValido
                                        3 -> loteLimpio.isNotBlank() && loteConflicto == null && fechaCoincideLoteExistente
                                        else -> puedeGuardar
                                    }
                                    val resumenVenc = if (vencimientoNormalizado != null) formatearFechaCorta(vencimientoNormalizado) else "Sin fecha"
                                    val resumenLoteTxt = loteLimpio.ifBlank { "Sin lote" }
                                    PanelResumenEnVivoEntrada(
                                        pasoActual = pasoActual,
                                        totalPasos = totalPasosDer,
                                        producto = producto,
                                        lenguaje = lenguaje,
                                        stockActual = stockActual,
                                        cajasAgregadas = captura.totalCajas,
                                        resumenCantidadYUso = resumenCantidadYUso,
                                        resumenVencimiento = resumenVenc,
                                        resumenLote = resumenLoteTxt,
                                        resumenCosto = resumenCosto,
                                        etiquetaGuardarDirecto = etiquetaGuardarDirecto,
                                        puedeAvanzarPaso = puedeAvanzarDer,
                                        puedeGuardar = puedeGuardar,
                                        procesando = procesando,
                                        onSaltarAPaso = { pasoActual = it },
                                        onGuardarDirecto = ejecutarGuardado
                                    )
                                }
                            }
                        }
                        }
                    }

                    com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote(
                        visible = exito,
                        tipo = com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.INGRESAR_STOCK,
                        detalle = "${captura.textoCaptura()} agregadas a ${producto.nombre}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (pedirConfirmacionDescarte) {
        DialogoAccionApple(
            icono = Icons.Outlined.RemoveCircleOutline,
            colorIcono = EstiloApple.ambar,
            titulo = "¿Descartar este ingreso?",
            mensaje = "Escribiste un lote, una fecha o una nota. Si sales ahora, " +
                "el ingreso no se registrará y esos datos se perderán.",
            onCerrar = { pedirConfirmacionDescarte = false },
            textoPrincipal = "Seguir editando",
            onPrincipal = { pedirConfirmacionDescarte = false },
            textoSecundario = "Descartar y salir",
            onSecundario = {
                pedirConfirmacionDescarte = false
                onCerrarRegistro()
            },
            colorSecundario = EstiloApple.rojo
        )
    }
}

/**
 * Verdadero si el lote tiene una compra formal o un costo comercial.
 */
internal fun LoteProducto.tieneCostoOFactura(): Boolean =
    (nroFactura.isNotBlank() && ProductoParser.esFacturaFormal(nroFactura)) ||
        costoCompraUnitario > 0.0 ||
        costoUltimoIngreso > 0.0

/**
 * Aviso de lote comercial con la salida directa a un lote libre.
 */
@Composable
private fun AvisoLoteComercialEntrada(
    sugerencia: String,
    onUsarSugerencia: () -> Unit
) {
    Surface(
        color = EstiloApple.ambar.copy(alpha = 0.10f),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Ese lote ya tiene costo o factura",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
            }
            Text(
                text = "No se mezcla una entrada física con una compra. Usa un lote libre:",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
            if (sugerencia.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EstiloApple.acento.copy(alpha = 0.12f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onUsarSugerencia() }
                ) {
                    Text(
                        text = "Usar $sugerencia",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * Aviso cuando el lote ya existe con otra fecha, con la fecha real a un toque.
 */
@Composable
private fun AvisoFechaDistintaEntrada(
    lote: String,
    fechaEsperada: String,
    onUsarFecha: () -> Unit
) {
    Surface(
        color = EstiloApple.ambar.copy(alpha = 0.10f),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "El lote $lote ya está registrado con otra fecha",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Su vencimiento real es $fechaEsperada. Un mismo lote no puede tener dos fechas.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = EstiloApple.acento.copy(alpha = 0.12f),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onUsarFecha() }
            ) {
                Text(
                    text = "Usar $fechaEsperada",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.acento,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}
