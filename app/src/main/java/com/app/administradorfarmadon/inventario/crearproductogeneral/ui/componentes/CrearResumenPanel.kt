package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDSizes
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoGuardadoProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaAplicacionIa
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.filasResultado
import kotlinx.coroutines.delay

/**
 * Panel Derecho (40%): Resumen Ejecutivo y Feedback de Guardado en Vivo.
 * Transición fluida entre estados: Ficha ──ž” Subiendo ──ž” Éxito ──ž” Error con Reintento.
 */
@Composable
fun CrearResumenPanel(
    state: CrearProductoUiState,
    onSave: () -> Unit,
    onRegistrarOtro: () -> Unit,
    onCargarStockInicial: (String) -> Unit = {},
    onSalir: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .clip(FDShapes.Medium),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(FDSpacing.xxl)
        ) {
            AnimatedContent(
                targetState = state.estadoGuardado,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "EstadoGuardadoTransicion"
            ) { estado ->
                when (estado) {
                    EstadoGuardadoProducto.IDLE -> {
                        EstadoIdlePanel(
                            state = state,
                            onSave = onSave
                        )
                    }

                    EstadoGuardadoProducto.GUARDANDO -> {
                        PanelVerificacionGuardado(
                            nombre = state.nombre,
                            fasesCompletadas = state.fasesCompletadas,
                            faseActual = state.faseVerificacionActual
                        )
                    }

                    EstadoGuardadoProducto.EXITO -> {
                        EstadoExitoPanel(
                            productoNombre = state.productoGuardadoNombre.ifBlank { state.nombre },
                            onCargarStockInicial = {
                                val prodId = state.productoGuardadoId ?: ""
                                onCargarStockInicial(prodId)
                            },
                            onRegistrarOtro = onRegistrarOtro,
                            onSalir = onSalir
                        )
                    }

                    EstadoGuardadoProducto.ERROR -> {
                        EstadoErrorPanel(
                            mensajeError = state.mensajeErrorGuardado ?: "Ocurrió un error al guardar. Revisa tu conexión.",
                            fasesCompletadas = state.fasesCompletadas,
                            faseFallida = state.faseFallida,
                            onReintentar = onReintentar
                        )
                    }
                }
            }
        }
    }
}

// ── 1. ESTADO IDLE: FICHA Y BOTÓN PRIMARIO DOMINANTE ──
@Composable
private fun EstadoIdlePanel(
    state: CrearProductoUiState,
    onSave: () -> Unit
) {
    val esMedicamento = state.esMedicamento
    val listoParaGuardar = state.listoParaGuardar

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RESUMEN DE LA FICHA",
                    style = FDType.Label.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.TextSecondary,
                        letterSpacing = 1.sp
                    )
                )

                if (listoParaGuardar) {
                    Surface(
                        color = FDColors.SuccessSubtle,
                        shape = FDShapes.XSmall,
                        border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "LISTO PARA GUARDAR",
                            style = FDType.Caption.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = FDColors.Success
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    val badgeTexto = when {
                        state.productoExistenteDuplicado != null -> "CÓDIGO DUPLICADO"
                        state.camposPendientes.isNotEmpty() -> "PENDIENTE: ${state.camposPendientes.joinToString(", ").uppercase()}"
                        else -> "DATOS INCOMPLETOS"
                    }
                    val isError = state.productoExistenteDuplicado != null || state.errores.isNotEmpty()
                    Surface(
                        color = if (isError) FDColors.ErrorSubtle else FDColors.TextTertiary.copy(alpha = 0.1f),
                        shape = FDShapes.XSmall,
                        border = BorderStroke(0.5.dp, if (isError) FDColors.Error.copy(alpha = 0.4f) else FDColors.Border)
                    ) {
                        Text(
                            text = badgeTexto,
                            style = FDType.Caption.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isError) FDColors.Error else FDColors.TextTertiary
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)) {
                Text(
                    text = state.nombre.ifBlank { "NOMBRE DEL PRODUCTO" }.uppercase(),
                    style = FDType.Heading2.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.nombre.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.categoriaNombre.ifBlank { "Sin categoría" },
                    style = FDType.Caption.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                )

                // Badges sanitarios y comerciales sobrios
                val badges = buildList {
                    if (state.permiteFraccionar) add("FRACCIONABLE")
                    if (state.requiereReceta) add("RECETA MÉDICA")
                    if (state.esRefrigerado) add("REFRIGERADO")
                }
                if (badges.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        badges.forEach { b ->
                            Surface(
                                color = FDColors.Primary.copy(alpha = 0.08f),
                                shape = FDShapes.XSmall,
                                border = BorderStroke(0.8.dp, FDColors.Primary.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = b,
                                    style = FDType.Caption.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.Primary
                                    ),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.md)) {
                if (state.principioActivo.isNotBlank()) {
                    ResumenItemRow(
                        icon = Icons.Outlined.Science,
                        label = "Principio Activo",
                        value = state.principioActivo
                    )
                }

                val presTexto = when {
                    state.empaque.isNotBlank() && state.medidaConcentracion.isNotBlank() -> "${state.empaque} · ${state.medidaConcentracion}"
                    state.empaque.isNotBlank() -> state.empaque
                    state.medidaConcentracion.isNotBlank() -> state.medidaConcentracion
                    else -> "—"
                }

                ResumenItemRow(
                    icon = Icons.Outlined.Inventory2,
                    label = "Presentación",
                    value = presTexto
                )

                ResumenItemRow(
                    icon = Icons.Outlined.LocalShipping,
                    label = "Proveedor habitual",
                    value = state.proveedorNombre.ifBlank { "Ninguna (opcional)" }
                )

                if (state.codigoBarras.isNotBlank()) {
                    ResumenItemRow(
                        icon = Icons.Outlined.QrCodeScanner,
                        label = "Código de Barras",
                        value = state.codigoBarras,
                        isError = state.productoExistenteDuplicado != null
                    )
                }

                if (esMedicamento || state.requiereReceta || state.esRefrigerado) {
                    ResumenItemRow(
                        icon = Icons.AutoMirrored.Outlined.Assignment,
                        label = "Condición de Venta",
                        value = if (state.requiereReceta) "Receta" else "Libre"
                    )
                    ResumenItemRow(
                        icon = Icons.Outlined.AcUnit,
                        label = "Conservación",
                        value = if (state.esRefrigerado) "Refrigerado" else "Ambiente"
                    )
                }
            }
        }

        // BOTÓN PRIMARIO DOMINANTE
        // Pared anti-prisa: si "Con receta" o el principio activo los puso la IA,
        // GUARDAR espera 3 segundos mostrando qué revisar. No es un botón extra:
        // es el mismo botón esperando. Si la persona toca el campo, el brillo
        // se va y la pared se levanta sola. La categoría queda fuera a propósito:
        // un error ahí se arregla con renombrar, sin multa.
        val recetaDeIa = state.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_RECETA)
        val principioDeIa = state.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_PRINCIPIO)
        val pared = listoParaGuardar && (recetaDeIa || principioDeIa)
        var segundosPared by remember(pared) {
            mutableIntStateOf(if (pared) 3 else 0)
        }
        LaunchedEffect(pared) {
            if (!pared) return@LaunchedEffect
            segundosPared = 3
            while (segundosPared > 0) {
                delay(1000)
                segundosPared--
            }
        }
        val botonTexto = when {
            state.productoExistenteDuplicado != null -> "CÓDIGO DE BARRAS DUPLICADO"
            !state.envaseYUnidadCombinan -> "ENVASE Y UNIDAD NO COMBINAN"
            state.avisoCategoriaParecida != null -> "GUARDAR OTRA VEZ: CREAR CATEGORÍA NUEVA"
            pared && segundosPared > 0 && recetaDeIa -> "REVISA: EXIGE RECETA ($segundosPared)"
            pared && segundosPared > 0 -> "REVISA: PRINCIPIO ACTIVO ($segundosPared)"
            listoParaGuardar -> "GUARDAR EN INVENTARIO"
            else -> "COMPLETA LOS CAMPOS OBLIGATORIOS (*)"
        }
        FDBotonPrimario(
            texto = botonTexto,
            onClick = onSave,
            habilitado = listoParaGuardar && !(pared && segundosPared > 0),
            icono = Icons.Default.Check,
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick()
        )
    }
}

// ── 3. ESTADO ÉXITO: CONFIRMACIÓN Y ACCIONES SIGUIENTES ──
@Composable
private fun EstadoExitoPanel(
    productoNombre: String,
    onCargarStockInicial: () -> Unit,
    onRegistrarOtro: () -> Unit,
    onSalir: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cabecera limpia de confirmación (sin sobrecargas)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
        ) {
            Spacer(modifier = Modifier.height(18.dp))

            com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback(
                resId = R.raw.anim_exito,
                isLoop = false,
                size = 78.dp
            )

            Text(
                text = "Producto registrado con éxito",
                style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = productoNombre.uppercase(),
                style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.Primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = FDSpacing.md)
            )
        }

        // Acciones siguientes: claras, separadas y directas
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            // Opción 1: Ingresar stock físico ahora mismo
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FDBotonPrimario(
                    texto = "CARGAR STOCK DE ESTANTERÍA",
                    onClick = onCargarStockInicial,
                    icono = Icons.Default.Add,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick()
                )
                Text(
                    text = "Para mercadería física que ya tienes en botica (sin factura ni montos).",
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Si compraste a un proveedor con factura, ingresa por Compras.",
                    style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Opción 2: Opciones de navegación
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FDBotonSecundario(
                    texto = "+ Crear otro",
                    onClick = onRegistrarOtro,
                    modifier = Modifier.weight(1f)
                )

                FDBotonSecundario(
                    texto = "Ir al inventario",
                    onClick = onSalir,
                    icono = Icons.AutoMirrored.Filled.ArrowBack,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ── 4. ESTADO ERROR: ALERTA CLARA, RESULTADO DEL CHECKLIST Y REINTENTO ──
@Composable
private fun EstadoErrorPanel(
    mensajeError: String,
    fasesCompletadas: List<FaseVerificacion>,
    faseFallida: FaseVerificacion?,
    onReintentar: () -> Unit
) {
    val filas = filasResultado(
        fasesCompletadas = fasesCompletadas,
        faseFallida = faseFallida
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback(
                resId = R.raw.anim_error,
                isLoop = false,
                size = 90.dp
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
            ) {
                Text(
                    text = "NO SE PUDO GUARDAR",
                    style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = FDColors.Error),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = mensajeError,
                    style = FDType.Body.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary, textAlign = TextAlign.Center),
                    modifier = Modifier.padding(horizontal = FDSpacing.xl)
                )
            }

            // Resultado real del intento: lo verificado, el paso exacto que falló
            // y lo que no llegó a revisarse. Sin huecos ni pasos maquillados.
            if (filas.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    filas.forEach { fila ->
                        FilaVerificacionItem(fila = fila)
                    }
                }
            }

            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(FDSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tus datos siguen intactos en el formulario de la izquierda. Si cambiaste algo, se incluirá al reintentar.",
                        style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                    )
                }
            }
        }

        // BOTÓN REINTENTAR DOMINANTE (52.dp)
        FDBotonPrimario(
            texto = "REINTENTAR GUARDADO",
            onClick = onReintentar,
            icono = Icons.Default.Refresh,
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick()
        )
    }
}

@Composable
private fun ResumenItemRow(
    icon: ImageVector,
    label: String,
    value: String,
    isError: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isError) FDColors.Error else FDColors.TextTertiary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = FDType.Caption.copy(color = if (isError) FDColors.Error else FDColors.TextSecondary, fontSize = 11.5.sp)
            )
        }
        Text(
            text = value,
            style = FDType.BodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = if (isError) FDColors.Error else FDColors.TextPrimary,
                fontSize = 12.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
