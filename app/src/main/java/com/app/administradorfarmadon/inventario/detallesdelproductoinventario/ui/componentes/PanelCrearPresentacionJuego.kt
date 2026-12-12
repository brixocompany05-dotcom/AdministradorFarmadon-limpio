package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillRapidaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.X
import java.util.Locale
import java.util.UUID
import kotlin.math.round
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Panel compacto en 3 decisiones simples estilo Apple 2026 para crear una
 * nueva presentación directamente dentro de Precios, manteniendo visible
 * la lista "Cómo se vende" a la izquierda.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelCrearPresentacionJuego(
    producto: MoldeProductos,
    unitMaster: String,
    limiteContenido: Double,
    costoUnitarioBase: Double,
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    presentacionesExistentes: List<PresentacionProducto>,
    raizPresentacionId: String,
    onCerrar: () -> Unit,
    onCrearPresentacion: (PresentacionProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    val empaquesLista = remember(empaquesDisponibles) {
        empaquesDisponibles.ifEmpty { listOf("Blíster", "Sobre", "Unidad", "Frasco", "Ampolla") }
    }
    val scope = rememberCoroutineScope()

    var paso by remember(producto.indice) { mutableIntStateOf(1) }
    var empaqueElegido by remember(producto.indice) { mutableStateOf("") }
    var unidadElegida by remember(producto.indice) { mutableStateOf(unitMaster) }
    var cantidadElegida by remember(producto.indice) { mutableDoubleStateOf(1.0) }
    var precioTexto by remember(producto.indice) { mutableStateOf("") }
    var nombrePersonalizado by remember(producto.indice) { mutableStateOf("") }
    var nombreEditadoManual by remember(producto.indice) { mutableStateOf(false) }
    var estadoProceso by remember(producto.indice) { mutableStateOf<String?>(null) }
    var errorValidacion by remember(producto.indice) { mutableStateOf<String?>(null) }

    val procesando = estadoProceso != null

    val nombreAuto = remember(empaqueElegido, cantidadElegida, unidadElegida) {
        if (empaqueElegido.isBlank() || cantidadElegida <= 0.0) ""
        else CrearContrato.nombrePresentacion(empaqueElegido, cantidadElegida, unidadElegida)
    }
    val nombreFinal = if (nombreEditadoManual && nombrePersonalizado.isNotBlank()) {
        nombrePersonalizado.trim()
    } else {
        nombreAuto
    }

    val errorDuplicadoLive = remember(
        nombreFinal,
        empaqueElegido,
        cantidadElegida,
        unidadElegida,
        unitMaster,
        presentacionesExistentes
    ) {
        if (empaqueElegido.isBlank()) null
        else PreciosYFraccionamientoValidator.validarDuplicadoNuevaPresentacion(
            nombre = nombreFinal,
            empaque = empaqueElegido,
            cantidad = cantidadElegida,
            unidad = unidadElegida,
            unidadMaestra = unitMaster,
            presentacionesExistentes = presentacionesExistentes
        )
    }

    LaunchedEffect(cantidadElegida, empaqueElegido, unidadElegida, nombreFinal) {
        errorValidacion = null
    }

    val precioNum = precioTexto.toDoubleOrNull() ?: 0.0
    val tieneCosto = costoUnitarioBase > 0.0001
    val rentabilidad = remember(costoUnitarioBase, limiteContenido, cantidadElegida, precioNum, unidadElegida, unitMaster) {
        PreciosYFraccionamientoValidator.calcularRentabilidad(
            costoBaseUnitario = costoUnitarioBase,
            limiteContenidoMaestro = limiteContenido,
            cantidad = cantidadElegida,
            precioVenta = precioNum,
            unidadCantidad = unidadElegida,
            unidadMaestra = unitMaster
        )
    }
    val costoProporcional = rentabilidad.costoProporcional
    val ganancia = rentabilidad.ganancia
    val margen = rentabilidad.margenPorcentual

    val cantTexto = if (cantidadElegida % 1.0 == 0.0) {
        cantidadElegida.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", cantidadElegida)
    }
    val maxTexto = if (limiteContenido % 1.0 == 0.0) {
        limiteContenido.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", limiteContenido)
    }

    val unidadesValidas = remember(empaqueElegido, unidadesDisponibles, unitMaster) {
        val filtradas = unidadesDisponibles.filter {
            empaqueElegido.isBlank() || CatalogoEmpaques.combinaEnvaseYUnidad(empaqueElegido, it)
        }
        if (filtradas.isNotEmpty()) filtradas else listOf(unitMaster.ifBlank { "Und" })
    }

    TarjetaAccionLoteApple(modifier = modifier.wrapContentHeight()) {
        // Cabecera compacta de la tarjeta
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (paso > 1) {
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable { paso = (paso - 1).coerceAtLeast(1) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.ArrowLeft,
                                contentDescription = "Paso anterior",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = when (paso) {
                            1 -> "¿Cómo la vas a vender?"
                            2 -> "¿Cuántas unidades trae cada $empaqueElegido?"
                            else -> "¿A cuánto la vas a vender?"
                        },
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = when (paso) {
                            1 -> "Paso 1 de 3 · Elige el envase"
                            2 -> "Paso 2 de 3 · Máximo $maxTexto $unidadElegida"
                            else -> "Paso 3 de 3 · $nombreFinal"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }

            Surface(
                color = EstiloApple.fondoPista,
                shape = CircleShape,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onCerrar() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Cancelar",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
        AnimatedContent(
            targetState = paso,
            transitionSpec = {
                val adelante = targetState >= initialState
                (fadeIn(tween(180)) + slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) {
                    if (adelante) it / 5 else -it / 5
                }) togetherWith (fadeOut(tween(140)) + slideOutHorizontally(tween(150)) {
                    if (adelante) -it / 6 else it / 6
                })
            },
            label = "pasosInlineCrearPresentacion"
        ) { pActual ->
            when (pActual) {
                1 -> {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            empaquesLista.forEachIndexed { idx, emp ->
                                val selec = empaqueElegido.equals(emp, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (selec) EstiloApple.fondoTarjeta else Color.Transparent)
                                        .clickable {
                                            empaqueElegido = emp
                                            unidadElegida = unidadesDisponibles.firstOrNull {
                                                CatalogoEmpaques.combinaEnvaseYUnidad(emp, it)
                                            } ?: unitMaster.ifBlank { "Und" }
                                            cantidadElegida = when {
                                                emp.contains("Blíster", true) || emp.contains("Blister", true) ->
                                                    minOf(10.0, limiteContenido.coerceAtLeast(1.0))
                                                else -> 1.0
                                            }
                                            paso = 2
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Package,
                                        contentDescription = null,
                                        tint = FDColors.TextPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = emp,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = FeatherIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (idx < empaquesLista.lastIndex) {
                                    HorizontalDivider(
                                        color = EstiloApple.bordeTarjeta,
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 45.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)
                        ) {
                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = CircleShape,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = cantidadElegida > 1.0) {
                                        cantidadElegida = (cantidadElegida - 1.0).coerceAtLeast(1.0)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = FeatherIcons.Minus,
                                        contentDescription = "Restar",
                                        tint = FDColors.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = cantTexto,
                                    style = EstiloApple.tituloSeccion.copy(
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = EstiloApple.textoTitulo
                                )
                                Text(
                                    text = unidadElegida,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                    color = EstiloApple.textoSecundario
                                )
                            }

                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = CircleShape,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = cantidadElegida + 1.0 <= limiteContenido + 0.001) {
                                        cantidadElegida = (cantidadElegida + 1.0).coerceAtMost(limiteContenido)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = FeatherIcons.Plus,
                                        contentDescription = "Sumar",
                                        tint = FDColors.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        val atajos = remember(limiteContenido) {
                            listOf(1.0, 2.0, 5.0, 10.0, 12.0, 20.0)
                                .filter { it <= limiteContenido + 0.001 }
                                .distinct()
                        }
                        if (atajos.size > 1) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                atajos.forEach { valor ->
                                    PillRapidaAccionLote(
                                        texto = "${valor.toLong()} $unidadElegida",
                                        onClick = { cantidadElegida = valor }
                                    )
                                }
                            }
                        }

                        if (unidadesValidas.size > 1) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                unidadesValidas.forEach { uni ->
                                    PillRapidaAccionLote(
                                        texto = uni,
                                        onClick = { unidadElegida = uni }
                                    )
                                }
                            }
                        }

                        if (errorDuplicadoLive != null) {
                            Text(
                                text = errorDuplicadoLive,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.rojo
                            )
                        }

                        BotonPastilla(
                            texto = if (errorDuplicadoLive != null) "Elige otra cantidad" else "Continuar",
                            icono = FeatherIcons.ArrowRight,
                            colorFondo = EstiloApple.acento,
                            habilitado = cantidadElegida > 0.001 &&
                                cantidadElegida <= limiteContenido + 0.001 &&
                                errorDuplicadoLive == null,
                            onClick = { paso = 3 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                        )
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CampoInsetApple(
                            valor = precioTexto,
                            onValorChange = { raw ->
                                val limpio = raw.filter { it.isDigit() || it == '.' }
                                if (limpio.count { it == '.' } <= 1) {
                                    precioTexto = limpio
                                }
                            },
                            placeholder = "0.00",
                            prefijo = MonedaHelper.simboloMoneda(),
                            teclado = KeyboardType.Decimal,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (tieneCosto) {
                            val textoGana = if (precioNum > 0.0) {
                                val signo = if (ganancia >= 0) "+" else ""
                                "Te cuesta ${MonedaHelper.formatearSimple(costoProporcional)} · Ganas $signo${MonedaHelper.formatearSimple(ganancia)} (${String.format(Locale.US, "%.0f", margen)}%)"
                            } else {
                                "Te cuesta ${MonedaHelper.formatearSimple(costoProporcional)}"
                            }
                            Text(
                                text = textoGana,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                color = when {
                                    precioNum > 0.0 && ganancia < 0 -> EstiloApple.rojo
                                    precioNum > 0.0 -> EstiloApple.verde
                                    else -> FDColors.TextSecondary
                                }
                            )
                        }

                        if (tieneCosto && costoProporcional > 0.01) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(30, 50, 80).forEach { pct ->
                                    val sugerido = round(costoProporcional * (1.0 + pct / 100.0) * 10.0) / 10.0
                                    PillRapidaAccionLote(
                                        texto = "+$pct% (${MonedaHelper.formatearSimple(sugerido)})",
                                        onClick = {
                                            precioTexto = String.format(Locale.US, "%.2f", sugerido)
                                        }
                                    )
                                }
                            }
                        }

                        CampoInsetApple(
                            valor = if (nombreEditadoManual) nombrePersonalizado else nombreAuto,
                            onValorChange = {
                                nombreEditadoManual = true
                                nombrePersonalizado = it
                            },
                            placeholder = "Nombre (ej. $nombreAuto)",
                            modifier = Modifier.fillMaxWidth()
                        )

                        val errorFinal = errorValidacion ?: errorDuplicadoLive
                        if (errorFinal != null) {
                            Text(
                                text = errorFinal,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.rojo
                            )
                        }

                        val listo = empaqueElegido.isNotBlank() &&
                            cantidadElegida > 0.001 &&
                            cantidadElegida <= limiteContenido + 0.001 &&
                            precioNum > 0.0 &&
                            nombreFinal.isNotBlank() &&
                            errorDuplicadoLive == null

                        BotonPastilla(
                            texto = when {
                                procesando -> estadoProceso.orEmpty()
                                errorDuplicadoLive != null -> "Presentación duplicada"
                                precioNum <= 0.0 -> "Pon el precio al público"
                                else -> "Crear presentación"
                            },
                            icono = FeatherIcons.Check,
                            colorFondo = EstiloApple.acento,
                            habilitado = listo && !procesando,
                            cargando = procesando,
                            onClick = {
                                if (procesando) return@BotonPastilla
                                scope.launch {
                                    estadoProceso = "Revisando presentación…"
                                    delay(320L)
                                    val dup = PreciosYFraccionamientoValidator.validarDuplicadoNuevaPresentacion(
                                        nombre = nombreFinal,
                                        empaque = empaqueElegido,
                                        cantidad = cantidadElegida,
                                        unidad = unidadElegida,
                                        unidadMaestra = unitMaster,
                                        presentacionesExistentes = presentacionesExistentes
                                    )
                                    if (dup != null) {
                                        estadoProceso = null
                                        errorValidacion = dup
                                        return@launch
                                    }
                                    estadoProceso = "Creando presentación…"
                                    delay(240L)
                                    estadoProceso = null
                                    onCrearPresentacion(
                                        PresentacionProducto(
                                            presentacionId = UUID.randomUUID().toString(),
                                            nombre = nombreFinal,
                                            empaque = empaqueElegido,
                                            cantidad = cantidadElegida,
                                            unidadMedida = unidadElegida,
                                            precioventa = precioNum,
                                            presentacionPadreId = raizPresentacionId,
                                            esSoloConteo = false
                                        )
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                        )
                    }
                }
            }
        }
        }
    }
}
