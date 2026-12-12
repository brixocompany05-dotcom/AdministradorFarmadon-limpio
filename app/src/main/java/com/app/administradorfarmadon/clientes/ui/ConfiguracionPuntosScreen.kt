package com.app.administradorfarmadon.clientes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.clientes.logica.FidelizacionReglas
import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaInterruptor
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronLeft
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Pantalla dedicada de **Configuración · Programa de puntos**.
 *
 * Vive separada de la vista diaria de CRM y dentro de Configuración → Módulos
 * opcionales, para que activar o ajustar puntos se entienda claramente como
 * preferencia de la farmacia y no compita con el registro diario de clientes.
 */
@Composable
fun ConfiguracionPuntosScreen(
    onBack: () -> Unit
) {
    val repo = remember { ClientesRepository() }
    val alcance = rememberCoroutineScope()
    val configFlow by SessionManager.fidelizacionConfigFlow.collectAsStateWithLifecycle()
    val simboloMoneda = remember { SessionManager.monedaSimbolo.ifBlank { "S/" } }

    var cargando by remember { mutableStateOf(true) }
    var procesando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var esError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cargando = true
        repo.obtenerConfigFidelizacion()
        cargando = false
    }

    val claveVersion = configFlow.actualizadoEnMs to configFlow.activo
    var activo by remember(claveVersion) { mutableStateOf(configFlow.activo) }
    var montoTxt by remember(claveVersion) {
        mutableStateOf(
            if (configFlow.montoPorPunto % 1.0 == 0.0) configFlow.montoPorPunto.toInt().toString()
            else String.format(Locale.US, "%.2f", configFlow.montoPorPunto)
        )
    }
    var minCanjeTxt by remember(claveVersion) {
        mutableStateOf(configFlow.puntosMinimosCanje.toString())
    }
    var valorTxt by remember(claveVersion) {
        mutableStateOf(String.format(Locale.US, "%.2f", configFlow.valorCanjePorPunto))
    }

    val validacion = remember(montoTxt, minCanjeTxt, valorTxt) {
        FidelizacionReglas.validarInputs(montoTxt, minCanjeTxt, valorTxt)
    }
    val puedeGuardar = validacion.esValido && !procesando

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
                            .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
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
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Configuración · Programa de puntos",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = "Define si tus clientes acumulan puntos por sus compras y cuánto descuentan en caja",
                            style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                        )
                    }
                }

                if (cargando && configFlow.actualizadoEnMs == 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = EstiloApple.acento
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = "1 · ACTIVAR O PAUSAR PROGRAMA EN LA FARMACIA",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        color = EstiloApple.textoMuted
                                    ),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                )

                                FilaInterruptor(
                                    etiqueta = "Acumular y canjear puntos en caja",
                                    detalle = if (activo) {
                                        "Encendido: los clientes con DNI o RUC suman puntos al pagar y pueden canjear descuentos."
                                    } else {
                                        "Apagado: en caja no se muestran puntos ni descuentos por fidelización."
                                    },
                                    activo = activo,
                                    onToggle = { if (!procesando) activo = !activo }
                                )

                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                                    thickness = 0.5.dp
                                )

                                Text(
                                    text = "2 · REGLAS DE ACUMULACIÓN Y CANJE",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        color = EstiloApple.textoMuted
                                    ),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )

                                Column(
                                    modifier = Modifier
                                        .alpha(if (activo) 1f else 0.5f)
                                        .padding(horizontal = 18.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val focoMonto = remember { FocusRequester() }
                                    val focoMinCanje = remember { FocusRequester() }
                                    val focoValorPunto = remember { FocusRequester() }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        FDTextField(
                                            value = montoTxt,
                                            onValueChange = {
                                                montoTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                                    .replace(',', '.')
                                            },
                                            label = "1 PUNTO POR CADA ($simboloMoneda)",
                                            placeholder = "10",
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Decimal,
                                                imeAction = ImeAction.Next
                                            ),
                                            enabled = !procesando,
                                            focusRequester = focoMonto,
                                            alSiguiente = { focoMinCanje.requestFocus() },
                                            mostrarLimpiar = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        FDTextField(
                                            value = minCanjeTxt,
                                            onValueChange = { minCanjeTxt = it.filter { c -> c.isDigit() }.take(5) },
                                            label = "MÍNIMO PARA CANJEAR (PTS)",
                                            placeholder = "20",
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Next
                                            ),
                                            enabled = !procesando,
                                            focusRequester = focoMinCanje,
                                            alSiguiente = { focoValorPunto.requestFocus() },
                                            mostrarLimpiar = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    FDTextField(
                                        value = valorTxt,
                                        onValueChange = {
                                            valorTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                                .replace(',', '.')
                                        },
                                        label = "DESCUENTO POR CADA PUNTO ($simboloMoneda)",
                                        placeholder = "0.25",
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = ImeAction.Done
                                        ),
                                        enabled = !procesando,
                                        focusRequester = focoValorPunto,
                                        mostrarLimpiar = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (validacion.esValido) {
                                        val montoOk = validacion.montoPorPunto ?: 10.0
                                        val minOk = validacion.puntosMinimosCanje ?: 20L
                                        val valOk = validacion.valorCanjePorPunto ?: 0.25
                                        val previewCfg = FidelizacionConfig(
                                            activo = true,
                                            montoPorPunto = montoOk,
                                            puntosMinimosCanje = minOk,
                                            valorCanjePorPunto = valOk
                                        )
                                        val ptsEjemplo = FidelizacionReglas.calcularPuntosGanados(50.0, previewCfg)
                                        val descEjemplo = minOk * valOk
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = EstiloApple.fondoSubbloque,
                                            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Ejemplo claro en tu mostrador:",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = EstiloApple.textoTitulo
                                                )
                                                Text(
                                                    text = "• Con una compra de $simboloMoneda 50.00 el cliente suma $ptsEjemplo punto(s).\n" +
                                                        "• Al juntar $minOk puntos recibe $simboloMoneda ${String.format(Locale.US, "%.2f", descEjemplo)} de descuento.",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.sp,
                                                        color = EstiloApple.textoSecundario
                                                    )
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = validacion.mensajePendiente.orEmpty(),
                                            style = EstiloApple.auxiliar.copy(color = EstiloApple.rojo)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val montoOk = validacion.montoPorPunto ?: return@Button
                                            val minOk = validacion.puntosMinimosCanje ?: return@Button
                                            val valOk = validacion.valorCanjePorPunto ?: return@Button
                                            procesando = true
                                            mensaje = null
                                            alcance.launch {
                                                val res = repo.guardarConfigFidelizacion(
                                                    FidelizacionConfig(
                                                        activo = activo,
                                                        montoPorPunto = montoOk,
                                                        puntosMinimosCanje = minOk,
                                                        valorCanjePorPunto = valOk
                                                    )
                                                )
                                                procesando = false
                                                esError = res.isFailure
                                                mensaje = if (res.isSuccess) {
                                                    if (activo) "Programa de puntos activado en toda la farmacia."
                                                    else "Programa de puntos pausado correctamente."
                                                } else {
                                                    res.exceptionOrNull()?.message ?: "No se pudo guardar."
                                                }
                                            }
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
                                            text = if (procesando) "Guardando…" else "Guardar configuración de puntos",
                                            style = EstiloApple.cuerpo.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (puedeGuardar) Color.White else EstiloApple.textoMuted
                                            )
                                        )
                                    }

                                    if (mensaje != null) {
                                        Text(
                                            text = mensaje!!,
                                            style = EstiloApple.auxiliar.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (esError) EstiloApple.rojo else EstiloApple.verde
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}
