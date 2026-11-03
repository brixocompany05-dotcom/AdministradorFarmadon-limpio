package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionAnulacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionCuarentena
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionVencimiento

/**
 * Inspector Lateral Deslizable de Gestión de Lote (Estilo macOS / iPadOS Pro).
 *
 * Sigue 100% el diseño Apple Inset Grouped aprobado en el mockup:
 * - Cabecera ejecutiva con tipografía San Francisco y botón circular de cierre.
 * - Métricas resumidas de stock (Apto para venta vs En cuarentena).
 * - Grupo 1: Dispensación en Mostrador con segmented control nativo Apple.
 * - Grupo 2: Control Sanitario y Cuarentena con filas limpias y acciones por pastilla.
 * - Grupo 3: Trazabilidad y Fechas (Vencimiento, Proveedor, Factura).
 * - Acción Inferior: Zona de anulación administrativa sobria y sin ruido.
 */
@Composable
internal fun InspectorGestionLote(
    lote: LoteProducto,
    p: MoldeProductos,
    loteEnUso: LoteProducto?,
    isPrivileged: Boolean,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit = {},
    onCerrar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (empaqueSingular, empaquePlural) = resolverPerfilUnidad(p)
    val esPrioritario = remember(p.lotePrioritarioId, lote) {
        ProductDetailMapper.esLotePrioritario(lote, p.lotePrioritarioId)
    }

    var procesandoPrioridad by remember { mutableStateOf(false) }

    // Estado local para sub-formulario de Cuarentena
    var modoCuarentena by remember { mutableStateOf<Int?>(null) } // null = reposo, 1 = bloquear, 2 = liberar
    var procesandoCuarentena by remember { mutableStateOf(false) }
    var errorCuarentena by remember { mutableStateOf<String?>(null) }

    // Estado local para corrección de vencimiento
    var editandoVencimiento by remember { mutableStateOf(false) }
    var procesandoVencimiento by remember { mutableStateOf(false) }
    var errorVencimiento by remember { mutableStateOf<String?>(null) }

    // Estado local para anulación
    var confirmandoAnulacion by remember { mutableStateOf(false) }
    var motivoAnulacionStr by remember { mutableStateOf("") }
    var procesandoAnulacion by remember { mutableStateOf(false) }
    var errorAnulacion by remember { mutableStateOf<String?>(null) }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Cabecera Inspector Apple Pro ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lote ${lote.numero.uppercase()}",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${p.nombre.ifBlank { "Producto" }} · ${formatearCantidadLote(lote.cantidad + lote.cantidadBloqueada)} $empaquePlural en inventario",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = EstiloApple.fondoPista,
                    shape = CircleShape,
                    border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { onCerrar() }
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // ── Mini resumen numérico (Apto vs Cuarentena) ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = EstiloApple.fondoSubbloque,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Apto para venta",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.textoMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${formatearCantidadLote(lote.cantidad)} $empaquePlural",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (lote.cantidad > 0.001) EstiloApple.verde else FDColors.TextPrimary
                            )
                        )
                    }
                }

                Surface(
                    color = EstiloApple.fondoSubbloque,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "En cuarentena",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.textoMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${formatearCantidadLote(lote.cantidadBloqueada)} $empaquePlural",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (lote.cantidadBloqueada > 0.001) EstiloApple.ambar else FDColors.TextSecondary
                            )
                        )
                    }
                }
            }

            // ── GRUPO 1: DISPENSACIÓN EN MOSTRADOR (CAJA) ──
            AppleGroup(header = "DISPENSACIÓN EN MOSTRADOR (CAJA)") {
                AppleRow(
                    title = "Prioridad de venta",
                    subtitle = if (esPrioritario) "Fijado manualmente como primero en caja"
                              else if (lote == loteEnUso) "Dispensación activa por rotación natural (FEFO)"
                              else "En cola de espera de vencimiento"
                ) {
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.separador)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            // Botón FEFO Natural
                            val activoFefo = !esPrioritario
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (activoFefo) EstiloApple.segmentoActivo else Color.Transparent)
                                    .clickable(enabled = !procesandoPrioridad && esPrioritario) {
                                        procesandoPrioridad = true
                                        onDefinirPrioridad(null) { procesandoPrioridad = false }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "FEFO Natural",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (activoFefo) FontWeight.Bold else FontWeight.Medium,
                                        color = if (activoFefo) EstiloApple.acento else FDColors.TextSecondary
                                    )
                                )
                            }

                            // Botón Prioritario
                            val activoPrio = esPrioritario
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (activoPrio) EstiloApple.segmentoActivo else Color.Transparent)
                                    .clickable(enabled = !procesandoPrioridad && !esPrioritario && (lote.cantidad > 0.001)) {
                                        procesandoPrioridad = true
                                        val nuevoId = lote.loteId.ifBlank { lote.numero }
                                        onDefinirPrioridad(nuevoId) { procesandoPrioridad = false }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Prioritario",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (activoPrio) FontWeight.Bold else FontWeight.Medium,
                                        color = if (activoPrio) EstiloApple.acento else FDColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // ── GRUPO 2: CONTROL SANITARIO Y CUARENTENA ──
            if (modoCuarentena != null) {
                TarjetaGestionCuarentena(
                    lote = lote,
                    empaqueSingular = empaqueSingular,
                    empaquePlural = empaquePlural,
                    modoCuarentena = modoCuarentena,
                    procesando = procesandoCuarentena || operacionesEnCurso.bloqueoLote,
                    error = errorCuarentena,
                    onIniciarModo = { modoCuarentena = it; errorCuarentena = null },
                    onCancelar = { modoCuarentena = null; errorCuarentena = null },
                    onConfirmar = { esBloqueo, cantNum, motivo ->
                        procesandoCuarentena = true
                        errorCuarentena = null
                        onCambiarBloqueo(lote, esBloqueo, cantNum, motivo.trim()) { res ->
                            procesandoCuarentena = false
                            if (res.isSuccess) {
                                modoCuarentena = null
                            } else {
                                errorCuarentena = res.exceptionOrNull()?.message ?: "Error al procesar"
                            }
                        }
                    },
                    onRegistrarSalida = { onRegistrarSalida(lote) }
                )
            } else {
                AppleGroup(header = "CONTROL SANITARIO Y CUARENTENA") {
                    if (lote.cantidad > 0.001) {
                        AppleRow(
                            title = "Retener en cuarentena",
                            subtitle = "Bloquea unidades para venta sin alterar factura"
                        ) {
                            BotonPastilla(
                                texto = "Retener unidades",
                                onClick = { modoCuarentena = 1 }
                            )
                        }
                    }

                    if (lote.cantidadBloqueada > 0.001) {
                        if (lote.cantidad > 0.001) {
                            HorizontalDivider(
                                color = EstiloApple.separador.copy(alpha = 0.5f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        AppleRow(
                            title = "Liberar de cuarentena",
                            subtitle = "Devuelve unidades aptas a mostrador"
                        ) {
                            BotonPastilla(
                                texto = "Liberar unidades",
                                principal = true,
                                onClick = { modoCuarentena = 2 }
                            )
                        }
                    }

                    if (lote.cantidad <= 0.001 && lote.cantidadBloqueada <= 0.001) {
                        Text(
                            text = "Lote sin existencias físicas para mover.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (lote.motivoBloqueo.isNotBlank() && lote.cantidadBloqueada > 0.001) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Motivo actual: ${lote.motivoBloqueo}",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                        )
                    }
                }
            }

            // ── GRUPO 3: TRAZABILIDAD Y FECHAS ──
            if (editandoVencimiento) {
                TarjetaGestionVencimiento(
                    vencimientoActual = lote.vencimiento,
                    editando = true,
                    procesando = procesandoVencimiento || operacionesEnCurso.correccionVencimiento,
                    error = errorVencimiento,
                    numeroLote = lote.numero,
                    onIniciarEdicion = { editandoVencimiento = true },
                    onCancelar = { editandoVencimiento = false; errorVencimiento = null },
                    onConfirmar = { nuevaFecha, motivo ->
                        procesandoVencimiento = true
                        errorVencimiento = null
                        onCorregirVencimiento(lote, nuevaFecha, motivo) { res ->
                            procesandoVencimiento = false
                            if (res.isSuccess) {
                                editandoVencimiento = false
                            } else {
                                errorVencimiento = res.exceptionOrNull()?.message ?: "Error al actualizar vencimiento"
                            }
                        }
                    }
                )
            } else {
                AppleGroup(header = "TRAZABILIDAD Y FECHAS") {
                    val diasVto = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                    val hintVto = when {
                        diasVto == null -> "Sin fecha registrada"
                        diasVto < 0 -> "Vencido (${lote.vencimiento})"
                        diasVto == 0 -> "Vence hoy (${lote.vencimiento})"
                        diasVto <= 30 -> "${lote.vencimiento} (Vence en $diasVto d)"
                        else -> "${lote.vencimiento} (Vence en ${diasVto / 30} m)"
                    }

                    AppleRow(
                        title = "Vencimiento",
                        subtitle = hintVto
                    ) {
                        BotonPastilla(
                            texto = "Modificar",
                            onClick = { editandoVencimiento = true }
                        )
                    }

                    HorizontalDivider(
                        color = EstiloApple.separador.copy(alpha = 0.5f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    AppleRow(
                        title = "Proveedor",
                        subtitle = null
                    ) {
                        Text(
                            text = lote.proveedorNombre.trim().ifBlank { "Sin proveedor" },
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextSecondary
                        )
                    }

                    HorizontalDivider(
                        color = EstiloApple.separador.copy(alpha = 0.5f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    AppleRow(
                        title = "Nro. de Factura",
                        subtitle = null
                    ) {
                        Text(
                            text = lote.nroFactura.trim().ifBlank { "S/F" },
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            // ── ACCIÓN INFERIOR: ZONA CRÍTICA (ADMINISTRADOR) ──
            if (isPrivileged) {
                if (confirmandoAnulacion) {
                    TarjetaGestionAnulacion(
                        lote = lote,
                        empaqueStr = empaquePlural,
                        confirmando = true,
                        motivo = motivoAnulacionStr,
                        onMotivoChange = { motivoAnulacionStr = it },
                        procesando = procesandoAnulacion || operacionesEnCurso.anular,
                        error = errorAnulacion,
                        onIniciarConfirmacion = {},
                        onCancelar = { confirmandoAnulacion = false; errorAnulacion = null },
                        onConfirmar = {
                            if (motivoAnulacionStr.trim().length < 5) {
                                errorAnulacion = "El motivo de anulación debe tener al menos 5 letras."
                                return@TarjetaGestionAnulacion
                            }
                            procesandoAnulacion = true
                            errorAnulacion = null
                            onAnularIngreso(lote, motivoAnulacionStr.trim()) { res ->
                                procesandoAnulacion = false
                                if (res.isSuccess) {
                                    confirmandoAnulacion = false
                                } else {
                                    errorAnulacion = res.exceptionOrNull()?.message ?: "Error al anular ingreso"
                                }
                            }
                        }
                    )
                } else {
                    val yaVendio = lote.ventasRegistradas > 0.001
                    val esFacturaFormal = lote.nroFactura.isNotBlank() && !lote.nroFactura.equals("S/F", ignoreCase = true)
                    val tieneCuarentena = lote.cantidadBloqueada > 0.001

                    when {
                        yaVendio -> {
                            Text(
                                text = "Lote con ventas fiscales registradas (no es anulable).",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = EstiloApple.textoMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                            )
                        }
                        esFacturaFormal -> {
                            Text(
                                text = "Lote de factura formal (${lote.nroFactura}). Anular desde Compras.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = EstiloApple.textoMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                            )
                        }
                        tieneCuarentena -> {
                            Text(
                                text = "Tiene unidades en cuarentena. Liberar o descartar antes de anular.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = EstiloApple.textoMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                            )
                        }
                        else -> {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = EstiloApple.rojo.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { confirmandoAnulacion = true }
                                    .bounceClick()
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Anular ingreso de este lote...",
                                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                                        color = EstiloApple.rojo
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Contenedor de Grupo Inset estilo Apple (Ajustes de iPadOS / macOS).
 */
@Composable
private fun AppleGroup(
    header: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = header,
            style = EstiloApple.tituloColumna.copy(fontSize = 11.sp, color = EstiloApple.textoMuted),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Surface(
            color = EstiloApple.fondoSubbloque,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                content = content
            )
        }
    }
}

/**
 * Fila Inset estilo Apple con título, subtítulo opcional y elemento de control a la derecha.
 */
@Composable
private fun AppleRow(
    title: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
        trailing()
    }
}
