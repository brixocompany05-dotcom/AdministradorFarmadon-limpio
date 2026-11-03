@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre

// FICHA — vista principal nítida del lote

@Composable
internal fun ContenidoFicha(
    product: MoldeProductos,
    lote: LoteProducto,
    fefoAutomatico: Boolean,
    esEsteElLotePrioritario: Boolean,
    onDefinirPrioridad: (Boolean, () -> Unit) -> Unit,
    isPrivileged: Boolean,
    onDismiss: () -> Unit,
    onAbrirCuarentena: () -> Unit,
    onAbrirHistorial: () -> Unit,
    onAbrirAnulacion: () -> Unit,
    diasVencimiento: Int?,
    colorVencimiento: Color,
    estaEnCuarentena: Boolean,
    esRefrigerado: Boolean,
    esControlado: Boolean,

    onCorregirVencimiento: (nuevoVencimiento: String, motivo: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> }
) {
    var isProcesandoPrioridad by remember { mutableStateOf(false) }
    // Corrección honesta del vencimiento mal tipeado (la fecha de la verdad física)
    var editandoVencimiento by remember { mutableStateOf(false) }
    var vencimientoNuevo by remember(lote.numero, lote.vencimiento) { mutableStateOf(lote.vencimiento) }
    var motivoCorreccion by remember { mutableStateOf("") }
    var procesandoCorreccion by remember { mutableStateOf(false) }
    var errorCorreccion by remember { mutableStateOf<String?>(null) }
    // Candado único: se apaga SOLO con la respuesta real del servidor (éxito o
    // error) vía onDefinirPrioridad. Jamás por reloj ni por re-emisión: con red
    // lenta un apagado adelantado re-habilitaba el botón y permitía disparar
    // dos escrituras de prioridad (R3/R11).
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Cabecera
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "LOTE",
                        style = FDType.Label.copy(fontSize = 10.sp, letterSpacing = 1.4.sp, color = FDColors.TextTertiary, fontWeight = FontWeight.Black)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = lote.numero.ifBlank { "Sin número" },
                            style = FDType.Heading2.copy(fontSize = 22.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = FDColors.TextPrimary, letterSpacing = (-0.5).sp)
                        )
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (estaEnCuarentena) FDColors.Warning else FDColors.Success))
                    }
                    Text(
                        text = buildString {
                            append(product.categoriaPrincipal.ifBlank { "Sin categoría" })
                            append(" · ")
                            append(lote.proveedorNombre.ifBlank { "Sin proveedor" })
                            val fecha = lote.fecha.ifBlank { lote.createdAt }
                            if (fecha.isNotBlank()) { append(" · "); append(fecha.take(10)) }
                        },
                        style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(FDColors.Background).border(0.5.dp, FDColors.Border, CircleShape).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Close, null, tint = FDColors.TextSecondary, modifier = Modifier.size(16.dp)) }
            }

            val esVencido = diasVencimiento != null && diasVencimiento < 0
            val esFechaIlegible = lote.vencimiento.isNotBlank() && lote.vencimiento != "—" && diasVencimiento == null

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PremiumPill(
                    texto = when {
                        esVencido -> "VENCIDO"
                        esFechaIlegible -> "FECHA POR REVISAR"
                        lote.cantidadBloqueada > 0 && lote.cantidad == 0.0 -> "CUARENTENA TOTAL"
                        lote.cantidadBloqueada > 0 -> {
                            val bloqFmt = if (lote.cantidadBloqueada % 1.0 == 0.0) lote.cantidadBloqueada.toLong().toString() else String.format(Locale.US, "%.2f", lote.cantidadBloqueada)
                            "CUARENTENA · $bloqFmt BLOQ."
                        }
                        else -> "ACTIVO · EN VENTA"
                    },
                    color = if (esVencido) FDColors.Error else if (esFechaIlegible) FDColors.TextSecondary else if (estaEnCuarentena) FDColors.Warning else FDColors.Success,
                    filled = !esFechaIlegible
                )
                if (esRefrigerado) PremiumPill(texto = "FRÍO 2° – 8°", color = FDColors.TextSecondary, filled = false, icono = Icons.Outlined.AcUnit)
                if (esControlado) PremiumPill(texto = "CONTROLADO", color = FDColors.Warning, filled = false, icono = Icons.Outlined.Shield)
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.7f), thickness = 0.5.dp)

            // Hero
            Surface(
                color = FDColors.SurfaceElevated,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("EXISTENCIA FÍSICA", style = FDType.Label.copy(fontSize = 10.sp, letterSpacing = 0.9.sp, color = FDColors.TextTertiary, fontWeight = FontWeight.Black))
                        val cantFmt = if (lote.cantidad % 1.0 == 0.0) lote.cantidad.toLong().toString() else String.format(Locale.US, "%.2f", lote.cantidad)
                        val bloqFmt = if (lote.cantidadBloqueada % 1.0 == 0.0) lote.cantidadBloqueada.toLong().toString() else String.format(Locale.US, "%.2f", lote.cantidadBloqueada)
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(cantFmt, style = FDType.NumericLg.copy(fontSize = 34.sp, fontWeight = FontWeight.Black, color = FDColors.Primary, letterSpacing = (-1).sp))
                            Text(product.empaque.ifBlank { product.unidadBase }.ifBlank { "Und." }, style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = FDColors.TextSecondary), modifier = Modifier.padding(bottom = 6.dp))
                        }
                        Text(
                            when {
                                esVencido -> "Lote vencido · retíralo del anaquel"
                                esFechaIlegible -> "Fecha no legible · corrige la fecha en Inventario"
                                lote.cantidadBloqueada > 0 -> "$cantFmt disp. · $bloqFmt en cuarentena"
                                else -> "Disponible en mostrador · listo para venta"
                            },
                            style = FDType.Caption.copy(fontSize = 11.sp, color = if (esVencido) FDColors.Error else FDColors.TextSecondary)
                        )
                    }
                    Box(modifier = Modifier.height(70.dp).width(1.dp).background(FDColors.Border.copy(alpha = 0.5f)))
                    Column(modifier = Modifier.weight(0.9f).padding(start = 16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("VENCIMIENTO", style = FDType.Label.copy(fontSize = 10.sp, letterSpacing = 0.9.sp, color = FDColors.TextTertiary, fontWeight = FontWeight.Black))
                            // Corrección de verdad: si al recibir se tipeó mal la fecha,
                            // no queda mintiendo para siempre ni obliga a anular el lote.
                            if (isPrivileged && !editandoVencimiento) {
                                Icon(
                                    Icons.Outlined.Edit, "Corregir vencimiento",
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .clickable { editandoVencimiento = true; vencimientoNuevo = lote.vencimiento; motivoCorreccion = ""; errorCorreccion = null }
                                )
                            }
                        }
                        Text(lote.vencimiento.ifBlank { "—" }, style = FDType.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Black, color = colorVencimiento, fontFamily = FontFamily.Monospace))
                        Surface(color = colorVencimiento.copy(alpha = 0.12f), shape = RoundedCornerShape(100.dp), border = BorderStroke(1.dp, colorVencimiento.copy(alpha = 0.35f))) {
                            Text(
                                when {
                                    diasVencimiento == null -> "Vigente"
                                    diasVencimiento < 0 -> "Vencido ${-diasVencimiento}d"
                                    diasVencimiento == 0 -> "Vence hoy"
                                    diasVencimiento <= 30 -> "Vence en $diasVencimiento días"
                                    else -> "Vigente · $diasVencimiento días"
                                },
                                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = colorVencimiento),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // ── Editor en línea: corregir vencimiento mal tipeado (con motivo real) ──
            if (editandoVencimiento) {
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "CORREGIR VENCIMIENTO DEL LOTE ${lote.numero}",
                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp),
                            color = FDColors.Primary
                        )
                        SelectorVencimientoPadre(
                            vencimiento = vencimientoNuevo,
                            onVencimientoChange = { vencimientoNuevo = it },
                            label = "Fecha correcta que dice el empaque"
                        )
                        EnterpriseInputField(
                            value = motivoCorreccion,
                            onValueChange = { motivoCorreccion = it; errorCorreccion = null },
                            enabled = !procesandoCorreccion,
                            label = "¿Por qué se corrige? *",
                            placeholder = "Escribe la razón real (me equivoqué al recibir, etc.)",
                            minLines = 2,
                            singleLine = false
                        )
                        errorCorreccion?.let {
                            Text(it, style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.Error)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { if (!procesandoCorreccion) { editandoVencimiento = false; errorCorreccion = null } },
                                enabled = !procesandoCorreccion,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) { Text("CANCELAR", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary) }
                            Button(
                                onClick = {
                                    if (!procesandoCorreccion && motivoCorreccion.trim().length >= 5) {
                                        procesandoCorreccion = true
                                        onCorregirVencimiento(vencimientoNuevo, motivoCorreccion) { result ->
                                            procesandoCorreccion = false
                                            if (result.isSuccess) {
                                                editandoVencimiento = false
                                                errorCorreccion = null
                                            } else {
                                                errorCorreccion = result.exceptionOrNull()?.message ?: "No se pudo corregir. Intenta de nuevo."
                                            }
                                        }
                                    } else if (motivoCorreccion.trim().length < 5) {
                                        errorCorreccion = "El motivo es obligatorio (mínimo 5 letras): toda corrección queda en el kardex."
                                    }
                                },
                                enabled = !procesandoCorreccion,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary, contentColor = FDColors.PrimaryText),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text(if (procesandoCorreccion) "GUARDANDO..." else "GUARDAR CORRECCIÓN", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.PrimaryText)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.7f), thickness = 0.5.dp)

            // Trazabilidad plana
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("TRAZABILIDAD", style = FDType.Label.copy(fontSize = 10.sp, letterSpacing = 1.sp, color = FDColors.TextTertiary, fontWeight = FontWeight.Bold), modifier = Modifier.padding(bottom = 10.dp))
                PremiumDossierRow(label = "Proveedor", value = lote.proveedorNombre.ifBlank { "Almacén General" })
                PremiumDivider()
                PremiumDossierRow(label = "Comprobante", value = lote.nroFactura.ifBlank { "S/C" })
                val fechaNacimiento = lote.fecha.ifBlank { lote.createdAt }
                if (fechaNacimiento.isNotBlank()) { PremiumDivider(); PremiumDossierRow(label = "Ingresó", value = fechaNacimiento) }
                if (product.registroSanitario.isNotBlank()) { PremiumDivider(); PremiumDossierRow(label = "Registro Sanitario", value = product.registroSanitario) }
                if (product.principioActivo.isNotBlank()) { PremiumDivider(); PremiumDossierRow(label = "Principio Activo", value = product.principioActivo) }
                if (product.ubicacion.isNotBlank()) { PremiumDivider(); PremiumDossierRow(label = "Ubicación", value = product.ubicacion) }
                val costo = com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote.costoUnitario(lote)
                val moneda = MonedaHelper.simboloMoneda()
                PremiumDivider()
                PremiumDossierRow(
                    label = "Costo unitario",
                    value = if (costo > 0.0) "$moneda ${String.format(Locale.US, "%.2f", costo)}" else "Sin costo de compra",
                    isMonospace = costo > 0.0
                )
            }
        }

        // Acciones ancladas
        Column(
            modifier = Modifier.fillMaxWidth().background(FDColors.SurfaceElevated).padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (fefoAutomatico) {
                    Surface(
                        modifier = Modifier.weight(1f).height(52.dp),
                        color = FDColors.Primary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.DateRange, null, tint = FDColors.Primary, modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text("FEFO AUTOMÁTICO ACTIVO", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp), color = FDColors.Primary)
                                Text("El lote que vence antes se consume primero", style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextSecondary)
                            }
                        }
                    }
                } else if (esEsteElLotePrioritario) {
                    Surface(
                        modifier = Modifier.weight(1f).height(52.dp),
                        color = FDColors.Warning.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Star, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text("LOTE PRINCIPAL DE CONSUMO", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp), color = FDColors.Warning)
                                Text("Se usa primero en cada venta", style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextSecondary)
                            }
                        }
                    }
                } else {
                    AccionLoteButtonPremium(
                        texto = if (isProcesandoPrioridad) "GUARDANDO..." else "ELEGIR ESTE LOTE DE CONSUMO",
                        icono = Icons.Outlined.Star,
                        tinteIcono = FDColors.TextSecondary,
                        onClick = {
                            if (!isProcesandoPrioridad) {
                                isProcesandoPrioridad = true
                                onDefinirPrioridad(true) { isProcesandoPrioridad = false }
                            }
                        },
                        enabled = isPrivileged && !isProcesandoPrioridad,
                        isProcesando = isProcesandoPrioridad,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!fefoAutomatico && esEsteElLotePrioritario && isPrivileged) {
                val restaurarProcesando = isProcesandoPrioridad
                if (restaurarProcesando) {
                    Row(modifier = Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.Warning)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("RESTAURANDO...", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.Warning))
                    }
                } else {
                    TextButton(onClick = {
                        if (!isProcesandoPrioridad) {
                            isProcesandoPrioridad = true
                            onDefinirPrioridad(false) { isProcesandoPrioridad = false }
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Restaurar orden automático (FEFO)", style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.Warning)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccionLoteButtonPremium(texto = "HISTORIAL DEL LOTE", icono = Icons.Outlined.History, tinteIcono = FDColors.Primary, onClick = onAbrirHistorial, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccionLoteButtonPremium(texto = "CUARENTENA", icono = Icons.Outlined.Lock, tinteIcono = FDColors.Warning, onClick = onAbrirCuarentena, modifier = Modifier.weight(1f))
            }
            val esLoteFormal = ProductoParser.esFacturaFormal(lote.nroFactura)
            if (esLoteFormal) {
                Surface(
                    color = FDColors.WarningSubtle,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Info, null, tint = FDColors.Warning, modifier = Modifier.size(16.dp))
                        Text(
                            "Este lote pertenece a una factura. Anule la factura o registre una nota de crédito desde Cuentas.",
                            style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onAbrirAnulacion).padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = FDColors.TextTertiary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Anular ingreso por error de digitación", style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = FDColors.TextTertiary))
                }
            }
        }
    }
}
