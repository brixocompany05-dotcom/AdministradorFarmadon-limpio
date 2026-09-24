package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.analitica_reportes.modelo.SucursalInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

private data class OpcionSeccionAnalitica(
    val clave: String,
    val titulo: String
)

private val OPCIONES_SECCION = listOf(
    OpcionSeccionAnalitica("RESUMEN", "Resumen General"),
    OpcionSeccionAnalitica("VENTAS", "Ventas y Facturación"),
    OpcionSeccionAnalitica("RENTABILIDAD", "Rentabilidad"),
    OpcionSeccionAnalitica("INVENTARIO", "Inventario y Stock"),
    OpcionSeccionAnalitica("COMPRAS", "Compras"),
    OpcionSeccionAnalitica("CLIENTES", "Clientes"),
    OpcionSeccionAnalitica("CAJA", "Caja y Movimientos")
)

@Composable
fun CabeceraAnaliticaReportes(
    nombreSedeActiva: String,
    sedeSeleccionada: String,
    sucursalesDisponibles: List<SucursalInfo>,
    mostrarSelectorSede: Boolean = false,
    viendoOtraSede: Boolean = false,
    nombreSedeOperativa: String = "",
    onSeleccionarSede: (String) -> Unit,
    subSeccionSeleccionada: String = "RESUMEN",
    onSeleccionarSubSeccion: (String) -> Unit = {},
    periodoActivo: PeriodoAnalitica,
    textoPeriodo: String,
    onSeleccionarPeriodo: (PeriodoAnalitica) -> Unit,
    onAbrirDialogoMes: () -> Unit,
    onAbrirDialogoRango: () -> Unit = {},
    fuentesFallidas: Map<*, String> = emptyMap<Any, String>(),
    onReintentar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.Background,
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ── LADO IZQUIERDO: TÍTULO PRINCIPAL DEL MÓDULO ───
                Text(
                    text = "Analítica y Reportes",
                    style = FDType.Heading1.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterPremium
                    ),
                    color = FDColors.TextPrimary
                )

                // ── LADO DERECHO: SELECTORES DESPLEGABLES SIN ÍCONOS ───
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    var selectorSeccionAbierto by remember { mutableStateOf(false) }
                    var selectorSedeAbierto by remember { mutableStateOf(false) }
                    var selectorPeriodoAbierto by remember { mutableStateOf(false) }

                    val seccionActual = OPCIONES_SECCION.find { it.clave == subSeccionSeleccionada } ?: OPCIONES_SECCION.first()

                    // 1. Selector Desplegable de Sección
                    Box {
                        Surface(
                            color = FDColors.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, FDColors.Primary.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable { selectorSeccionAbierto = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = seccionActual.titulo,
                                    style = FDType.Label.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterPremium
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = selectorSeccionAbierto,
                            onDismissRequest = { selectorSeccionAbierto = false },
                            modifier = Modifier.background(FDColors.SurfaceElevated)
                        ) {
                            OPCIONES_SECCION.forEach { op ->
                                val esSel = op.clave == subSeccionSeleccionada
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = op.titulo,
                                            style = FDType.Body.copy(fontSize = 13.sp),
                                            color = if (esSel) FDColors.TextPrimary else FDColors.TextSecondary,
                                            fontWeight = if (esSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSeleccionarSubSeccion(op.clave)
                                        selectorSeccionAbierto = false
                                    }
                                )
                            }
                        }
                    }

                    // 2. Selector de Sede: SOLO si es real (plan multi + >1 creada).
                    if (mostrarSelectorSede) {
                        Box {
                            Surface(
                                color = FDColors.SurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.clickable { selectorSedeAbierto = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = nombreSedeActiva,
                                        style = FDType.Label.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = InterPremium
                                        ),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = selectorSedeAbierto,
                                onDismissRequest = { selectorSedeAbierto = false },
                                modifier = Modifier.background(FDColors.SurfaceElevated)
                            ) {
                                sucursalesDisponibles.forEach { suc ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (suc.activa) suc.nombre else "${suc.nombre} (Inactiva)",
                                                style = FDType.Body.copy(fontSize = 13.sp),
                                                color = if (sedeSeleccionada == suc.id) FDColors.TextPrimary else FDColors.TextSecondary,
                                                fontWeight = if (sedeSeleccionada == suc.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onSeleccionarSede(suc.id)
                                            selectorSedeAbierto = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = nombreSedeActiva,
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = InterPremium
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 3. Selector de Período Limpio (SaaS Enterprise)
                    Surface(
                        color = FDColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.clickable { selectorPeriodoAbierto = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = textoPeriodo,
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = InterPremium
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (selectorPeriodoAbierto) {
                        SelectorPeriodoPro(
                            periodoActivo = periodoActivo,
                            onSeleccionarPeriodo = { opcion ->
                                onSeleccionarPeriodo(opcion)
                                selectorPeriodoAbierto = false
                            },
                            onAbrirDialogoMes = {
                                selectorPeriodoAbierto = false
                                onAbrirDialogoMes()
                            },
                            onDismiss = { selectorPeriodoAbierto = false }
                        )
                    }
                }
            }

            // ── CINTA VER-NO-OPERAR: mirando otra sede, solo lectura ──
            if (viendoOtraSede) {
                Surface(
                    color = FDColors.Primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Solo vista: miras $nombreSedeActiva · operas en $nombreSedeOperativa",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterPremium
                        ),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Banner si hay fuentes con error de lectura
            if (fuentesFallidas.isNotEmpty()) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Información Parcial: Fuentes pendientes por red (${fuentesFallidas.size})",
                                style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF92400E)
                            )
                        }
                        TextButton(
                            onClick = onReintentar,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Reintentar", style = FDType.Label.copy(fontSize = 11.sp), color = Color(0xFFB45309))
                        }
                    }
                }
            }
        }
    }
}
