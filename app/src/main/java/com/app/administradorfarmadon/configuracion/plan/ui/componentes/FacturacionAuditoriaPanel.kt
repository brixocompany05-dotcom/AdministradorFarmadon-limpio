package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Clock
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Headphones
import com.app.administradorfarmadon.configuracion.plan.datos.HistorialPagoItem
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionMapper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpciones
import java.util.Calendar

/**
 * Historial y auditoría de pagos del plan, con el aspecto de iOS.
 *
 * @param planInfo Información real del plan.
 * @param historial Movimientos registrados.
 * @param onVerConstancia Aviso al abrir la constancia de un pago.
 * @param whatsappCobranzas Teléfono publicado por la central BRIXO.
 * @param mensajeAsesor Texto inicial del chat con el asesor.
 * @param s Medidas adaptativas del tema.
 */
@Composable
fun FacturacionAuditoriaPanel(
    planInfo: PlanFacturacionInfo,
    historial: List<HistorialPagoItem>,
    onVerConstancia: (HistorialPagoItem) -> Unit,
    whatsappCobranzas: String = "",
    mensajeAsesor: String = "Hola BRIXO, tengo una duda con mi facturación.",
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val context = LocalContext.current
    val calendar = Calendar.getInstance()
    val mesActual = calendar.get(Calendar.MONTH)
    val anoActual = calendar.get(Calendar.YEAR)

    var mesSeleccionado by remember { mutableIntStateOf(mesActual) }
    var anoSeleccionado by remember { mutableIntStateOf(anoActual) }
    var avisoAsesor by remember { mutableStateOf<String?>(null) }

    val meses = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )
    val anosDisponibles = (2024..anoActual).toList().reversed()
    val mesesPermitidos = if (anoSeleccionado == anoActual) meses.take(mesActual + 1) else meses

    LaunchedEffect(anoSeleccionado) {
        if (anoSeleccionado == anoActual && mesSeleccionado > mesActual) {
            mesSeleccionado = mesActual
        }
    }

    val historialFiltrado = remember(historial, mesSeleccionado, anoSeleccionado) {
        historial.filter { item ->
            PlanFacturacionMapper.enMesPeriodo(item.fechaMs, mesSeleccionado, anoSeleccionado)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = FeatherIcons.FileText,
                    color = EstiloApple.turquesa
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Historial y auditoría",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(EstiloApple.verde.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Total pagado",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                    )
                    Text(
                        text = "${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.precioPagado)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (planInfo.saldoPendiente > 0) EstiloApple.rojo.copy(alpha = 0.08f) else EstiloApple.fondoPista,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Saldo pendiente",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                    )
                    Text(
                        text = "${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.saldoPendiente)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (planInfo.saldoPendiente > 0) EstiloApple.rojo else FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectorPeriodo(
                    label = "Mes",
                    opciones = mesesPermitidos,
                    seleccionado = meses[mesSeleccionado],
                    onSeleccion = { mesSeleccionado = meses.indexOf(it) },
                    modifier = Modifier.weight(1.5f)
                )
                SelectorPeriodo(
                    label = "Año",
                    opciones = anosDisponibles.map { it.toString() },
                    seleccionado = anoSeleccionado.toString(),
                    onSeleccion = { anoSeleccionado = it.toInt() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            if (historialFiltrado.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Clock,
                            contentDescription = null,
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "No hay movimientos registrados para ${meses[mesSeleccionado]} $anoSeleccionado",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 14.dp)
                ) {
                    items(historialFiltrado) { item ->
                        ItemFacturaAuditoria(
                            item = item,
                            monedaSimbolo = planInfo.monedaSimbolo,
                            onClick = onVerConstancia
                        )
                    }
                }
            }
        }

        // Soporte comercial
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!avisoAsesor.isNullOrBlank()) {
                AvisoErrorPlan(mensaje = avisoAsesor.orEmpty())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = FeatherIcons.Headphones,
                    color = EstiloApple.acento
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Soporte comercial BRIXO",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "¿Dudas con tu facturación? Contáctanos.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                BotonPastilla(
                    texto = "Hablar con asesor",
                    onClick = {
                        avisoAsesor = abrirWhatsappBrixo(
                            context = context,
                            telefono = whatsappCobranzas,
                            mensaje = mensajeAsesor.ifBlank { "Hola BRIXO, tengo una duda con mi facturación." }
                        )
                    },
                    habilitado = whatsappCobranzas.isNotBlank()
                )
            }
        }
    }
}

/**
 * Selector de mes o año con el aspecto de iOS: campo gris con la flecha del
 * desplegable y menú con el visto bueno a la derecha.
 *
 * @param label Nombre del campo.
 * @param opciones Opciones disponibles.
 * @param seleccionado Opción vigente.
 * @param onSeleccion Aviso con la opción elegida.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun SelectorPeriodo(
    label: String,
    opciones: List<String>,
    seleccionado: String,
    onSeleccion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandido by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.fondoCampo)
                    .clickable { expandido = true }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = seleccionado,
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                    color = FDColors.TextPrimary
                )
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(16.dp)
                )
            }
            MenuOpciones(
                expanded = expandido,
                onDismissRequest = { expandido = false },
                opciones = opciones,
                opcionVacia = null,
                seleccionado = seleccionado,
                onSeleccion = {
                    onSeleccion(it)
                    expandido = false
                }
            )
        }
    }
}

/**
 * Fila de un movimiento del historial, con el aspecto de iOS.
 *
 * @param item Movimiento real registrado.
 * @param monedaSimbolo Símbolo de la moneda del negocio.
 * @param onClick Aviso al abrir la constancia.
 */
@Composable
private fun ItemFacturaAuditoria(
    item: HistorialPagoItem,
    monedaSimbolo: String,
    onClick: (HistorialPagoItem) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .clickable { onClick(item) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(EstiloApple.verde.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.Check,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.concepto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.fecha} · Operación: ${item.numeroOperacion.ifBlank { "N/A" }}",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$monedaSimbolo ${"%.2f".format(item.monto)}",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )
    }
}
