package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.formatearCantidadLote

/**
 * Catálogo canónico de motivos sanitarios auditables para retener unidades en cuarentena.
 */
private val MOTIVOS_RETENCION_SANITARIA = listOf(
    "Empaque roto o frasco deteriorado",
    "Sospecha de alteración o reporte de calidad",
    "Alerta sanitaria oficial o retiro de mercado",
    "Rotulado ilegible o falta de precinto",
    "Separación para devolución a distribuidor",
    "Falla en cadena de frío o conservación",
    "Inspección preventiva interna"
)

/**
 * Catálogo canónico de motivos sanitarios auditables para liberar unidades de cuarentena a venta.
 */
private val MOTIVOS_LIBERACION_SANITARIA = listOf(
    "Inspección sanitaria interna aprobada",
    "Dictamen de calidad favorable del fabricante",
    "Verificación de integridad física conforme",
    "Aclaración documental con distribuidor",
    "Reincorporación autorizada a mostrador",
    "Corrección de retención preventiva previa"
)

/**
 * Bloque de Gestión: Control Sanitario y Cuarentena de Lotes.
 *
 * Permite retener unidades temporalmente fuera de la venta por rotura de empaque,
 * sospecha de calidad o devolución pendiente a distribuidor, así como liberarlas
 * de vuelta a mostrador sin alterar la factura de compra original.
 *
 * Cumple con los pilares SaaS de Farmadon:
 * - Selección de cantidad mediante sumador/restador estricto acotado al stock real (1..disponible).
 * - Selección de motivos por catálogo sanitario auditable (cero texto libre no estructurado).
 * - Deshabilitación total de gestión si el lote no cuenta con existencias físicas.
 * - Botones con textos cortos, centrados y alto contraste en modo oscuro AMOLED.
 */
@Composable
internal fun TarjetaGestionCuarentena(
    lote: LoteProducto,
    empaqueSingular: String,
    empaquePlural: String,
    modoCuarentena: Int?,
    procesando: Boolean,
    error: String?,
    onIniciarModo: (Int) -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: (esBloqueo: Boolean, cantidad: Double, motivo: String) -> Unit,
    onRegistrarSalida: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tieneBloqueo = lote.cantidadBloqueada > 0.001
    val hayDisponibles = lote.cantidad > 0.001
    val sinStockTotal = !tieneBloqueo && !hayDisponibles

    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── Cabecera limpia y neutral ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(FDColors.Surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                sinStockTotal -> Icons.Outlined.Shield
                                tieneBloqueo -> Icons.Outlined.Lock
                                else -> Icons.Outlined.Shield
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (tieneBloqueo) FDColors.Primary else FDColors.TextSecondary
                        )
                    }
                    Column {
                        Text(
                            text = "CONTROL SANITARIO Y CUARENTENA",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = when {
                                sinStockTotal -> "Lote sin existencias (0 unidades)"
                                !hayDisponibles && tieneBloqueo -> "Todo el lote en cuarentena"
                                hayDisponibles && tieneBloqueo -> "Parcialmente en cuarentena"
                                else -> "Todo el stock apto para venta"
                            },
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                if (sinStockTotal) {
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border)
                    ) {
                        Text(
                            text = "AGOTADO",
                            style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (tieneBloqueo) {
                    Surface(
                        color = FDColors.PrimarySubtle,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = "EN CUARENTENA",
                            style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }


            // ── Balances de unidades (Aptas para venta vs Retenidas) ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val unidadDisp = if (lote.cantidad == 1.0) empaqueSingular else empaquePlural
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "DISPONIBLE EN MOSTRADOR",
                            style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${formatearCantidadLote(lote.cantidad)} $unidadDisp",
                            style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                            color = FDColors.TextPrimary
                        )
                    }
                }

                val unidadBloq = if (lote.cantidadBloqueada == 1.0) empaqueSingular else empaquePlural
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "EN CUARENTENA",
                            style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${formatearCantidadLote(lote.cantidadBloqueada)} $unidadBloq",
                            style = FDType.Body.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterPremium
                            ),
                            color = if (tieneBloqueo) FDColors.Primary else FDColors.TextSecondary
                        )
                    }
                }
            }

            // Motivo registrado de retención previa si existe
            if (lote.motivoBloqueo.isNotBlank() && tieneBloqueo) {
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Motivo de retención: ${lote.motivoBloqueo}",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            }

            // ── Acciones de Gestión de Cuarentena ──
            if (sinStockTotal) {
                // Si el lote tiene 0 stock total, no se permite ninguna acción porque carece de sentido lógico.
                // Queda cubierto de forma limpia sin botones ni controles engañosos.
            } else if (modoCuarentena == null) {
                // Modo Reposo: Mostrar únicamente las acciones válidas según el saldo físico real
                when {
                    // Caso 1: Todo el lote retenido (0 disponibles, >0 en cuarentena)
                    !hayDisponibles && tieneBloqueo -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onIniciarModo(2) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Primary,
                                    contentColor = FDColors.PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(38.dp)
                                    .bounceClick()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = FDColors.PrimaryText
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Liberar",
                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.PrimaryText
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onRegistrarSalida,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.BorderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = FDColors.Surface,
                                    contentColor = FDColors.TextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .bounceClick()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = FDColors.TextPrimary
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        "Descartar",
                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Caso 2: Parcialmente retenido (>0 disponibles y >0 en cuarentena)
                    hayDisponibles && tieneBloqueo -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onIniciarModo(2) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Primary,
                                    contentColor = FDColors.PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .bounceClick()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = FDColors.PrimaryText
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Liberar",
                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.PrimaryText
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { onIniciarModo(1) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.BorderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = FDColors.Surface,
                                    contentColor = FDColors.TextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .bounceClick()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = FDColors.TextPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Retener más",
                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Caso 3: Todo disponible en mostrador (>0 disponibles, 0 en cuarentena)
                    else -> {
                        Button(
                            onClick = { onIniciarModo(1) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Primary,
                                contentColor = FDColors.PrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .bounceClick()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = FDColors.PrimaryText
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Retener",
                                    style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.PrimaryText
                                )
                            }
                        }
                    }
                }
            } else {
                // ── Modo Formulario: Selección Estricta de Cantidad y Motivo ──
                val esBloqueo = (modoCuarentena == 1)
                val maxVal = if (esBloqueo) lote.cantidad else lote.cantidadBloqueada
                val minVal = if (maxVal < 1.0) maxVal else 1.0

                var cantidadSeleccionada by remember(modoCuarentena, maxVal) {
                    mutableStateOf(if (maxVal >= 1.0) 1.0 else maxVal)
                }
                var motivoSeleccionado by remember(modoCuarentena) {
                    mutableStateOf("")
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Paso 1: Cantidad con Sumador y Restador estricto
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (esBloqueo) "PASO 1: UNIDADES A RETENER" else "PASO 1: UNIDADES A LIBERAR",
                                style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )

                            StepperSanitario(
                                cantidad = cantidadSeleccionada,
                                minVal = minVal,
                                maxVal = maxVal,
                                empaqueSingular = empaqueSingular,
                                empaquePlural = empaquePlural,
                                onCantidadChange = { cantidadSeleccionada = it }
                            )
                        }
                    }

                    // Paso 2: Selector de motivo sanitario obligatorio (chips/opciones, cero texto manual)
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PASO 2: MOTIVO SANITARIO OBLIGATORIO",
                                style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )

                            SelectorMotivosSanitarios(
                                motivos = if (esBloqueo) MOTIVOS_RETENCION_SANITARIA else MOTIVOS_LIBERACION_SANITARIA,
                                motivoSeleccionado = motivoSeleccionado,
                                onSeleccionarMotivo = { motivoSeleccionado = it }
                            )
                        }
                    }

                    if (error != null) {
                        Surface(
                            color = FDColors.ErrorSubtle,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = error,
                                style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Error),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Botones de acción: cortos, centrados y alto contraste garantizado
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancelar,
                            enabled = !procesando,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, FDColors.BorderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = FDColors.Surface,
                                contentColor = FDColors.TextPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .bounceClick()
                        ) {
                            Text(
                                text = "Cancelar",
                                style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        }

                        val puedeConfirmar = !procesando && motivoSeleccionado.isNotBlank() && cantidadSeleccionada in minVal..maxVal
                        Button(
                            onClick = {
                                if (puedeConfirmar) {
                                    onConfirmar(esBloqueo, cantidadSeleccionada, motivoSeleccionado)
                                }
                            },
                            enabled = puedeConfirmar,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Primary,
                                contentColor = FDColors.PrimaryText,
                                disabledContainerColor = FDColors.Surface,
                                disabledContentColor = FDColors.TextDisabled
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(40.dp)
                                .bounceClick()
                        ) {
                            if (procesando) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = FDColors.PrimaryText
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (esBloqueo) Icons.Outlined.Lock else Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = if (puedeConfirmar) FDColors.PrimaryText else FDColors.TextDisabled
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (esBloqueo) "Retener" else "Liberar",
                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = if (puedeConfirmar) FDColors.PrimaryText else FDColors.TextDisabled,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

/**
 * Componente Sumador y Restador estricto de unidades para control sanitario.
 *
 * Impide valores menores a [minVal] o mayores a [maxVal], garantizando que el usuario
 * solo pueda operar las existencias reales que el lote posee.
 */
@Composable
private fun StepperSanitario(
    cantidad: Double,
    minVal: Double,
    maxVal: Double,
    empaqueSingular: String,
    empaquePlural: String,
    onCantidadChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val puedeRestar = cantidad > (minVal + 0.0001)
    val puedeSumar = cantidad < (maxVal - 0.0001)
    val unidadTexto = if (cantidad == 1.0) empaqueSingular else empaquePlural

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Botón Restar [-]
            Surface(
                color = if (puedeRestar) FDColors.Surface else FDColors.Surface.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (puedeRestar) FDColors.BorderStrong else FDColors.Border),
                modifier = Modifier
                    .size(44.dp)
                    .then(
                        if (puedeRestar) {
                            Modifier
                                .clickable {
                                    val nueva = (cantidad - 1.0).coerceAtLeast(minVal)
                                    onCantidadChange(nueva)
                                }
                                .bounceClick()
                        } else Modifier
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Restar 1",
                        tint = if (puedeRestar) FDColors.TextPrimary else FDColors.TextDisabled,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(18.dp))

            // Contador Numérico Central
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.widthIn(min = 120.dp)
            ) {
                Text(
                    text = formatearCantidadLote(cantidad),
                    style = FDType.Display.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterPremium
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = unidadTexto,
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.width(18.dp))

            // Botón Sumar [+]
            Surface(
                color = if (puedeSumar) FDColors.Surface else FDColors.Surface.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (puedeSumar) FDColors.BorderStrong else FDColors.Border),
                modifier = Modifier
                    .size(44.dp)
                    .then(
                        if (puedeSumar) {
                            Modifier
                                .clickable {
                                    val nueva = (cantidad + 1.0).coerceAtMost(maxVal)
                                    onCantidadChange(nueva)
                                }
                                .bounceClick()
                        } else Modifier
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Sumar 1",
                        tint = if (puedeSumar) FDColors.TextPrimary else FDColors.TextDisabled,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Atajos rápidos de selección táctil (1 unidad y Todo)
        if (maxVal > 1.0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetChipSanitario(
                    texto = "1 $empaqueSingular",
                    seleccionado = (cantidad == 1.0),
                    onClick = { onCantidadChange(1.0) }
                )
                PresetChipSanitario(
                    texto = "Todo (${formatearCantidadLote(maxVal)} $empaquePlural)",
                    seleccionado = (cantidad == maxVal),
                    onClick = { onCantidadChange(maxVal) }
                )
            }
        }
    }
}

/**
 * Chip de selección rápida de cantidad para control sanitario.
 */
@Composable
private fun PresetChipSanitario(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (seleccionado) FDColors.PrimarySubtle else FDColors.Surface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            width = if (seleccionado) 1.5.dp else 1.dp,
            color = if (seleccionado) FDColors.Primary else FDColors.BorderStrong
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .bounceClick()
    ) {
        Text(
            text = texto,
            style = FDType.Caption.copy(
                fontSize = 10.5.sp,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * Selector interactivo de motivos sanitarios auditables.
 *
 * Reemplaza la digitación manual no estructurada por un catálogo estandarizado
 * de razones farmacéuticas y sanitarias reconocidas.
 */
@Composable
private fun SelectorMotivosSanitarios(
    motivos: List<String>,
    motivoSeleccionado: String,
    onSeleccionarMotivo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        motivos.forEach { motivo ->
            val seleccionado = (motivo == motivoSeleccionado)
            Surface(
                color = if (seleccionado) FDColors.PrimarySubtle else FDColors.Surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    width = if (seleccionado) 1.5.dp else 1.dp,
                    color = if (seleccionado) FDColors.Primary else FDColors.Border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeleccionarMotivo(motivo) }
                    .bounceClick()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (seleccionado) FDColors.Primary else FDColors.SurfaceElevated)
                            .border(
                                width = 1.dp,
                                color = if (seleccionado) FDColors.Primary else FDColors.BorderStrong,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (seleccionado) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = FDColors.PrimaryText
                            )
                        }
                    }

                    Text(
                        text = motivo,
                        style = FDType.Body.copy(
                            fontSize = 11.sp,
                            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

