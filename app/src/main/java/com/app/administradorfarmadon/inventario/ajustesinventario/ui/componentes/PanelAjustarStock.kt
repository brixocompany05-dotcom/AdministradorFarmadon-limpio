package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AccionAjusteConteo
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteConteoRegla
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaOpcionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal

/**
 * Ajustar conteo: cuadrar el estante contra lo que dice el sistema (R25).
 *
 * Es su propia tarea, no un motivo escondido de Entrada o Salida. La persona
 * elige el lote, escribe cuántas unidades ve en la repisa y el sistema decide
 * SOLO si falta (salida por error de inventario) o sobra (ingreso por
 * sobrante), sin que nadie haga la resta mentalmente.
 *
 * Reglas que protege:
 * - La diferencia se calcula sobre el disponible real del lote; la cuarentena
 *   se cuenta aparte y se avisa, para no descuadrar lo bloqueado.
 * - Si el conteo coincide con el sistema no hay nada que guardar: el botón se
 *   apaga y lo dice.
 * - Solo quien puede operar inventario ajusta: el permiso se verifica antes de
 *   ofrecer la acción, no después de llenar todo (R3/R18).
 *
 * @param producto Ficha viva del producto.
 * @param loteInicial Lote que la persona estaba mirando en la tabla de lotes
 *   (nulo = el panel elige el único lote con stock, si hay uno).
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param mensajeError Causa real del último fallo de guardado.
 * @param reintentoDisponible Verdadero si reintentar con la misma identidad es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo se resuelve cerrando el registro.
 * @param puedeAjustar Verdadero si el rol puede operar inventario.
 * @param onRegistrarEntrada Registra el sobrante con la puerta canónica de entrada.
 * @param onRegistrarSalida Registra el faltante con la puerta canónica de salida.
 * @param onReintentar Repite el último intento con su misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onCerrarRegistro Vuelve a la ficha.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelAjustarStock(
    producto: MoldeProductos,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    puedeAjustar: Boolean,
    onRegistrarEntrada: (lote: String, vencimiento: String, cantidad: Double, tipo: String, motivo: String, costo: Double) -> Unit,
    onRegistrarSalida: (lote: String, cantidad: Double, tipo: String, motivo: String) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    loteInicial: LoteProducto? = null,
    onConfigurarAccionGuardar: ((puedeGuardar: Boolean, onGuardar: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lotesConDisponible = remember(producto.lotes) {
        producto.lotes.values
            .filter { it.cantidad > 0.001 }
            .sortedBy { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
    }
    // Abre con el lote que la persona ya estaba mirando en la tabla; si no hay
    // uno señalado, con el único lote con stock. Nunca arranca en cero cuando
    // hay un lote claro sobre la mesa (R22).
    var loteSeleccionadoClave by remember(loteInicial?.claveIdentidad) {
        val claveSugerida = loteInicial?.claveIdentidad
        val existeEnLaLista = claveSugerida != null &&
            lotesConDisponible.any { it.claveIdentidad == claveSugerida }
        mutableStateOf(
            if (existeEnLaLista) claveSugerida else lotesConDisponible.singleOrNull()?.claveIdentidad
        )
    }
    val loteSeleccionado = lotesConDisponible.firstOrNull { it.claveIdentidad == loteSeleccionadoClave }

    var contadas by remember { mutableDoubleStateOf(loteSeleccionado?.cantidad ?: 0.0) }
    var nota by remember { mutableStateOf("") }
    var observacionAbierta by remember { mutableStateOf(false) }

    val sistema = loteSeleccionado?.cantidad ?: 0.0
    val cuarentena = loteSeleccionado?.cantidadBloqueada ?: 0.0
    val decision = AjusteConteoRegla.diferencia(contadas, sistema)
    val accion = decision?.accion ?: AccionAjusteConteo.CUADRA
    val empaque = producto.empaque.ifBlank { producto.unidadBase }.ifBlank { "unidades" }
    // A un lote vencido solo se le descuenta: sumar unidades lo reviviría con
    // una fecha que ya no se puede vender. Y sin fecha legible la puerta de
    // entrada no puede sellar el lote, así que se avisa ANTES de guardar
    // (R3/R28: nunca dejar tocar Guardar para que el servidor rechace).
    val diasDelLote = loteSeleccionado?.let { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) }
    val loteVencido = diasDelLote != null && diasDelLote <= 0
    val fechaDelLoteIlegible = loteSeleccionado != null && diasDelLote == null
    val ingresoBloqueado = accion == AccionAjusteConteo.INGRESAR &&
        loteSeleccionado != null && (loteVencido || fechaDelLoteIlegible)

    // Al cambiar de lote, el contador arranca en lo que el sistema dice de ESE
    // lote: nada de arrastrar la cifra del lote anterior (R14).
    LaunchedEffect(loteSeleccionadoClave) {
        contadas = loteSeleccionado?.cantidad ?: 0.0
    }

    val hayDiferencia = accion != AccionAjusteConteo.CUADRA
    val puedeGuardar = loteSeleccionado != null && decision != null && hayDiferencia &&
        puedeAjustar && !procesando && !ingresoBloqueado

    val ejecutarAjuste: () -> Unit = {
        val lote = loteSeleccionado
        val decidido = decision
        if (lote != null && decidido != null && puedeGuardar && !procesando) {
            val motivo = if (nota.trim().isNotBlank()) {
                "Ajuste por conteo físico: ${nota.trim()}"
            } else {
                "Ajuste por conteo físico (sistema ${formatearCantidadDecimal(sistema)}, " +
                    "contado ${formatearCantidadDecimal(contadas)})"
            }
            when (decidido.accion) {
                AccionAjusteConteo.INGRESAR -> onRegistrarEntrada(
                    lote.numero.trim().uppercase(),
                    lote.vencimiento,
                    decidido.sobrante,
                    "SOBRANTE",
                    motivo,
                    0.0
                )
                AccionAjusteConteo.DESCONTAR -> onRegistrarSalida(
                    lote.numero.trim().uppercase(),
                    decidido.faltante,
                    "ERROR_INVENTARIO",
                    motivo
                )
                AccionAjusteConteo.CUADRA -> Unit
            }
        }
    }

    LaunchedEffect(puedeGuardar, procesando, contadas, loteSeleccionado, nota) {
        onConfigurarAccionGuardar?.invoke(puedeGuardar && !procesando, ejecutarAjuste)
    }

    val textoDireccion = when {
        ingresoBloqueado -> if (loteVencido) {
            "Este lote ya venció: solo puedes descontar unidades. " +
                "Si encontraste mercadería nueva, ingrésala con un lote vigente."
        } else {
            "Este lote no tiene una fecha de vencimiento legible: solo puedes descontar unidades. " +
                "Para sumar mercadería, usa Ingresar stock con un lote vigente."
        }
        !puedeAjustar -> "Solo el dueño o administración puede ajustar el inventario."
        loteSeleccionado == null -> "Elige el lote que vas a cuadrar."
        accion == AccionAjusteConteo.CUADRA -> "Todo cuadra: no hay nada que ajustar."
        accion == AccionAjusteConteo.INGRESAR ->
            "Faltaban ${formatearCantidadDecimal(decision?.sobrante ?: 0.0)} en el sistema: se ingresan."
        else ->
            "Sobraban ${formatearCantidadDecimal(decision?.faltante ?: 0.0)} en el sistema: se descuentan."
    }
    val colorDireccion = when {
        ingresoBloqueado -> FDColors.Warning
        !puedeAjustar || !hayDiferencia -> FDColors.TextTertiary
        accion == AccionAjusteConteo.INGRESAR -> FDColors.Success
        else -> FDColors.Error
    }

    val subtituloProducto = listOfNotNull(
        producto.categoriaNombre.ifBlank { null },
        producto.codigo.ifBlank { null }
    ).joinToString(" · ")

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // RESUMEN DISCRETO DEL PRODUCTO
                Surface(
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.separador),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = producto.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtituloProducto.isNotBlank()) {
                                Text(
                                    text = subtituloProducto,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoCampo,
                            modifier = Modifier.padding(start = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "STOCK TOTAL",
                                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextSecondary
                                )
                                Text(
                                    text = "${formatearCantidadDecimal(producto.stockDisponibleFisico)} $empaque",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                // SECCIÓN 1: LOTE A CUADRAR
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "LOTE A CUADRAR",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        Column {
                            lotesConDisponible.forEachIndexed { indice, lote ->
                                if (indice > 0) SeparadorFino()
                                val esSeleccionado = lote.claveIdentidad == loteSeleccionadoClave
                                FilaOpcionApple(
                                    icono = Icons.Outlined.LocalOffer,
                                    titulo = "Lote ${lote.numero.ifBlank { "sin número" }}",
                                    descripcion = textoLoteAjuste(lote, empaque),
                                    seleccionado = esSeleccionado,
                                    onClick = { loteSeleccionadoClave = lote.claveIdentidad }
                                )
                            }
                        }
                    }
                    if (cuarentena > 0.001) {
                        Text(
                            text = "Este lote tiene ${formatearCantidadDecimal(cuarentena)} $empaque en cuarentena: se cuentan aparte y no entran en el ajuste.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.Warning,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }

                // SECCIÓN 2: CONTEO EN LA REPISA (APPLE STEPPER ERGONÓMICO)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CONTEO EN LA REPISA",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Unidades físicas contadas",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = if (loteSeleccionado == null) "Elige un lote arriba"
                                        else "En sistema: ${formatearCantidadDecimal(sistema)} $empaque",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }

                                // Stepper nativo Apple dividido
                                StepperConteoApple(
                                    cantidad = contadas,
                                    onCantidadCambio = { contadas = it.coerceIn(0.0, 999999.0) },
                                    habilitado = puedeAjustar && !procesando && loteSeleccionado != null
                                )
                            }

                            SeparadorFino()

                            // Balance y diferencia
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = textoDireccion,
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = colorDireccion,
                                    modifier = Modifier.weight(1f)
                                )

                                val estadoPillColor = when {
                                    !hayDiferencia -> EstiloApple.grafito
                                    accion == AccionAjusteConteo.INGRESAR -> EstiloApple.verde
                                    else -> EstiloApple.rojo
                                }
                                val estadoPillTexto = when {
                                    loteSeleccionado == null -> "Sin lote"
                                    accion == AccionAjusteConteo.CUADRA -> "Cuadra"
                                    accion == AccionAjusteConteo.INGRESAR -> "+${formatearCantidadDecimal(decision?.sobrante ?: 0.0)} Sobra"
                                    else -> "−${formatearCantidadDecimal(decision?.faltante ?: 0.0)} Falta"
                                }
                                InsigniaCapsula(
                                    texto = estadoPillTexto,
                                    color = estadoPillColor
                                )
                            }
                        }
                    }
                }

                // SECCIÓN 3: OBSERVACIÓN COLAPSABLE (CERO ESPACIO POR DEFECTO)
                TarjetaGrupo {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .toqueApple { observacionAbierta = !observacionAbierta },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (nota.isBlank()) "+ Agregar nota o detalle de auditoría (opcional)"
                                else "Nota: \"$nota\"",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (nota.isBlank()) EstiloApple.acento else FDColors.TextPrimary
                            )
                            Icon(
                                imageVector = if (observacionAbierta) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (observacionAbierta) "Colapsar" else "Expandir",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (observacionAbierta) {
                            CampoInsetApple(
                                valor = nota,
                                onValorChange = { nota = it },
                                placeholder = "Ej: conteo mensual de anaquel, caja abierta…",
                                icono = Icons.Outlined.EditNote
                            )
                            Text(
                                text = "Quedará en el Kardex junto al ajuste, para que cualquiera entienda qué pasó.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }

                mensajeError?.let { err ->
                    AvisoErrorAjuste(
                        mensaje = err,
                        reintentoDisponible = reintentoDisponible,
                        errorRequiereReabrir = errorRequiereReabrir,
                        puedeElegirOtroLote = lotesConDisponible.size > 1,
                        procesando = procesando,
                        onReintentar = onReintentar,
                        onCorregir = onCorregir,
                        onElegirOtroLote = {
                            onCorregir()
                            loteSeleccionadoClave = null
                        },
                        onCerrar = onCerrarRegistro
                    )
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/**
 * Texto de una fila de lote para el ajuste: vencimiento y disponible real.
 *
 * @param lote Lote del producto.
 * @param empaque Nombre del envase para la cifra.
 * @return Descripción corta y legible.
 */
private fun textoLoteAjuste(lote: LoteProducto, empaque: String): String {
    val disponible = "${formatearCantidadDecimal(lote.cantidad)} $empaque"
    val vencimiento = lote.vencimiento.ifBlank { "sin vencimiento" }
    return "$disponible · vence $vencimiento"
}

/**
 * Stepper nativo de iPadOS/Apple para conteo físico en estante.
 *
 * Cápsula compacta con pulsadores táctiles [-] y [+] y campo de entrada central.
 *
 * @param cantidad Valor numérico actual contado.
 * @param onCantidadCambio Notificación de cambio de cifra contada.
 * @param habilitado Permite la edición si la orden no está bloqueada ni procesando.
 * @param modifier Modificador de diseño del componente.
 */
@Composable
private fun StepperConteoApple(
    cantidad: Double,
    onCantidadCambio: (Double) -> Unit,
    habilitado: Boolean,
    modifier: Modifier = Modifier
) {
    val cantStr = if (cantidad % 1.0 == 0.0) cantidad.toInt().toString() else cantidad.toString()
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(EstiloApple.fondoCampo)
            .border(0.5.dp, EstiloApple.separador, RoundedCornerShape(9.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Botón Circular Menos
        Box(
            modifier = Modifier
                .size(36.dp)
                .toqueApple(enabled = habilitado && cantidad > 0.0) {
                    val nueva = (cantidad - 1.0).coerceAtLeast(0.0)
                    onCantidadCambio(nueva)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (habilitado && cantidad > 0.0) EstiloApple.acento else FDColors.TextTertiary
            )
        }

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        // Entrada editable
        BasicTextField(
            value = cantStr,
            onValueChange = { str ->
                val limpio = str.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                val num = limpio.toDoubleOrNull() ?: 0.0
                onCantidadCambio(num)
            },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            cursorBrush = SolidColor(EstiloApple.acento),
            modifier = Modifier.width(52.dp),
            decorationBox = { campo ->
                Box(contentAlignment = Alignment.Center) {
                    campo()
                }
            }
        )

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        // Botón Circular Más
        Box(
            modifier = Modifier
                .size(36.dp)
                .toqueApple(enabled = habilitado) {
                    onCantidadCambio(cantidad + 1.0)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (habilitado) EstiloApple.acento else FDColors.TextTertiary
            )
        }
    }
}
