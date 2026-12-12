package com.app.administradorfarmadon.cuentas_por_cobrar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.configuracion.pos.modelo.PosFiadoConfig
import com.app.administradorfarmadon.cuentas_por_cobrar.logica.CuentasPorCobrarViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaInterruptor
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronLeft
import java.util.Locale

/**
 * Configuración del módulo opcional **Fiado y cuentas por cobrar**.
 *
 * Por defecto nace apagado (`activo = false`) para cadenas de farmacias que
 * cobran 100% al contado. Cuando un dueño de botica lo enciende aquí, aparece
 * automáticamente en Ventas (`PuntoVentaScreen`) para cobrar y administrar deudas.
 */
@Composable
fun ConfiguracionFiadoScreen(
    onBack: () -> Unit,
    onVerCuentasPorCobrar: () -> Unit = {},
    viewModel: CuentasPorCobrarViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.recargarTodo()
    }

    ProveedorTecladoVioraSiFalta(despejarTeclado = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .windowInsetsPadding(WindowInsets.systemBars),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoTarjeta)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            FeatherIcons.ChevronLeft,
                            contentDescription = "Volver",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Configuración · Reglas del fiado",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = "Módulo opcional para boticas · Apagado por defecto en cadenas",
                            style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when {
                        !uiState.esDueno -> AvisoFiadoCard(
                            titulo = "Solo el dueño puede activarlo",
                            cuerpo = "Dar crédito compromete el flujo de caja de la farmacia. " +
                                "Solo la cuenta del dueño puede encender o apagar el fiado en esta sede."
                        )

                        uiState.cargandoConfig -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = EstiloApple.acento
                            )
                        }

                        uiState.errorConfig != null -> Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = uiState.errorConfig ?: "No se pudo cargar la configuración.",
                                    style = EstiloApple.cuerpo.copy(color = EstiloApple.rojo)
                                )
                                OutlinedButton(
                                    onClick = viewModel::recargarTodo,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Reintentar")
                                }
                            }
                        }

                        else -> {
                            SeccionActivacionYReglas(
                                fiadoInicial = uiState.fiadoConfig,
                                claveVersion = (uiState.configuracionPos?.actualizadoEnMs ?: 0L) to
                                    (uiState.configuracionPos?.existeEnServidor ?: false),
                                simboloMoneda = uiState.simboloMoneda,
                                procesando = uiState.guardandoConfig,
                                mensaje = uiState.mensajeConfig,
                                esError = uiState.esErrorConfig,
                                onGuardar = { nuevoFiado ->
                                    viewModel.guardarFiadoSede(nuevoFiado)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun AvisoFiadoCard(titulo: String, cuerpo: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            Text(
                text = cuerpo,
                style = EstiloApple.cuerpo.copy(color = EstiloApple.textoSecundario)
            )
        }
    }
}

@Composable
private fun SeccionActivacionYReglas(
    fiadoInicial: PosFiadoConfig,
    claveVersion: Pair<Long, Boolean>,
    simboloMoneda: String,
    procesando: Boolean,
    mensaje: String?,
    esError: Boolean,
    onGuardar: (PosFiadoConfig) -> Unit
) {
    var activo by remember(claveVersion) { mutableStateOf(fiadoInicial.activo) }
    var parcial by remember(claveVersion) { mutableStateOf(fiadoInicial.permitirParcial) }
    var bloquearVencida by remember(claveVersion) { mutableStateOf(fiadoInicial.bloquearSiVencida) }
    var plazoTexto by remember(claveVersion) { mutableStateOf(fiadoInicial.plazoDiasDefecto.toString()) }
    var limiteTexto by remember(claveVersion) {
        mutableStateOf(
            if (fiadoInicial.limiteDefectoCentimos > 0L) {
                val m = fiadoInicial.limiteDefectoCentimos / 100.0
                if (m == m.toInt().toDouble()) m.toInt().toString()
                else String.format(Locale.US, "%.2f", m)
            } else {
                ""
            }
        )
    }

    val plazoValido = !activo || (plazoTexto.toIntOrNull()?.let { it >= 1 } == true)
    val puedeGuardar = plazoValido && !procesando

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Text(
                text = "1 · ACTIVAR MÓDULO OPCIONAL EN ESTA SEDE",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = EstiloApple.textoMuted
                ),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )

            FilaInterruptor(
                etiqueta = "Fiado y cuentas por cobrar",
                detalle = if (activo) {
                    "Activo: aparece «Fiar a cuenta» al cobrar y el acceso «Por cobrar» en Ventas"
                } else {
                    "Apagado: el sistema opera 100% al contado, sin mostrar fiado ni cuentas por cobrar"
                },
                activo = activo,
                onToggle = { if (!procesando) activo = !activo }
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EstiloApple.fondoSubbloque,
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (activo) "Así operará esta botica:" else "Modo cadena al contado:",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = if (activo) {
                            "• Solo aplica a clientes registrados con crédito habilitado.\n" +
                                "• Cada venta fiada alimenta Cuentas por cobrar en tiempo real.\n" +
                                "• Puedes revisar y cobrar abonos desde Ventas → Por cobrar o desde aquí."
                        } else {
                            "En Ventas, CRM y Sidebar no aparece ninguna opción ni aviso de fiado. " +
                                "Todas las ventas se cobran al contado como en una cadena farmacéutica."
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, color = EstiloApple.textoSecundario)
                    )
                }
            }

            HorizontalDivider(
                color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                thickness = 0.5.dp
            )

            Text(
                text = "2 · REGLAS POR DEFECTO (PARA CLIENTES NUEVOS)",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = EstiloApple.textoMuted
                ),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )

            Column(
                modifier = Modifier
                    .alpha(if (activo) 1f else 0.45f)
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val focoPlazo = remember { FocusRequester() }
                val focoLimite = remember { FocusRequester() }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    FDTextField(
                        value = plazoTexto,
                        onValueChange = { plazoTexto = it.filter { c -> c.isDigit() }.take(3) },
                        label = "PLAZO (DÍAS)",
                        placeholder = "15",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        enabled = activo && !procesando,
                        focusRequester = focoPlazo,
                        alSiguiente = { focoLimite.requestFocus() },
                        mostrarLimpiar = true,
                        modifier = Modifier.weight(1f)
                    )
                    FDTextField(
                        value = limiteTexto,
                        onValueChange = {
                            limiteTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                .replace(',', '.')
                        },
                        label = "LÍMITE POR CLIENTE ($simboloMoneda)",
                        placeholder = "Sin tope",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        enabled = activo && !procesando,
                        focusRequester = focoLimite,
                        mostrarLimpiar = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "El límite de cada cliente puede ajustarse de forma individual en Cuentas por cobrar.",
                    style = EstiloApple.auxiliar.copy(color = EstiloApple.textoMuted)
                )
            }

            FilaInterruptor(
                etiqueta = "Permitir pago parcial",
                detalle = "Una parte al contado ahora y el resto a la cuenta del cliente",
                activo = parcial,
                onToggle = { if (!procesando) parcial = !parcial }
            )

            FilaInterruptor(
                etiqueta = "Bloquear fiado nuevo si hay deuda vencida",
                detalle = "Con deuda vencida solo se permite abonar hasta ponerse al día",
                activo = bloquearVencida,
                onToggle = { if (!procesando) bloquearVencida = !bloquearVencida }
            )

            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val nuevo = PosFiadoConfig(
                            activo = activo,
                            plazoDiasDefecto = plazoTexto.toIntOrNull()?.coerceAtLeast(1) ?: 15,
                            limiteDefectoCentimos = ((limiteTexto.toDoubleOrNull() ?: 0.0) * 100.0)
                                .toLong()
                                .coerceAtLeast(0L),
                            permitirParcial = parcial,
                            bloquearSiVencida = bloquearVencida
                        )
                        onGuardar(nuevo)
                    },
                    enabled = puedeGuardar,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EstiloApple.acento,
                        disabledContainerColor = EstiloApple.fondoPista,
                        contentColor = Color.White,
                        disabledContentColor = EstiloApple.textoMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = if (procesando) "Guardando…" else "Guardar configuración de fiado",
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (puedeGuardar) Color.White else EstiloApple.textoMuted
                        )
                    )
                }
                if (mensaje != null) {
                    Text(
                        text = mensaje,
                        style = EstiloApple.auxiliar.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = if (esError) EstiloApple.rojo else EstiloApple.verde
                        )
                    )
                }
            }
        }
    }
}
