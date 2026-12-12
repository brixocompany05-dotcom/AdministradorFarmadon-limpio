package com.app.administradorfarmadon.cuentas_por_cobrar.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.cuentas_por_cobrar.logica.CuentasPorCobrarViewModel
import com.app.administradorfarmadon.cuentas_por_cobrar.logica.PestanaCartera
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaInterruptor
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.ContenidoRegistroAbono
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Settings
import compose.icons.feathericons.UserPlus
import compose.icons.feathericons.X
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Pantalla principal del submódulo opcional **Cuentas por cobrar (Fiado)**.
 *
 * Muestra primero la cartera real de clientes (saldos pendientes, clientes autorizados
 * para fiado y registro de abonos), manteniendo la configuración del módulo apartada
 * detrás de su icono discreto de ajustes para el dueño.
 */
@Composable
fun CuentasPorCobrarScreen(
    onBack: () -> Unit,
    onIrAConfigFiado: () -> Unit,
    viewModel: CuentasPorCobrarViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.recargarTodo()
    }

    val cuentaSeleccionada = uiState.cuentaSeleccionada
    BackHandler(enabled = cuentaSeleccionada != null) {
        viewModel.cerrarDetalle()
    }

    fun money(centimos: Long): String =
        "${uiState.simboloMoneda} ${
            String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(centimos))
        }"

    val ahoraMs = System.currentTimeMillis()

    if (cuentaSeleccionada != null) {
        DetalleCuentaPorCobrar(
            cuenta = cuentaSeleccionada,
            movimientos = uiState.movimientos,
            cargando = uiState.cargandoDetalle,
            error = uiState.errorDetalle,
            esDueno = uiState.esDueno,
            mostrarAbono = uiState.mostrarAbono,
            guardandoCredito = uiState.guardandoCreditoCliente,
            metodosAbono = uiState.metodosAbono,
            simboloMoneda = uiState.simboloMoneda,
            onVolver = viewModel::cerrarDetalle,
            onToggleAbono = {
                if (uiState.mostrarAbono) viewModel.cerrarPanelAbono()
                else viewModel.abrirPanelAbono()
            },
            onRegistrarAbono = viewModel::registrarAbono,
            onGuardarCreditoCliente = viewModel::guardarConfigCliente
        )
        return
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
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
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
                        Column {
                            Text(
                                text = "Cuentas por cobrar",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "Clientes con crédito habilitado, saldos pendientes y registro de abonos",
                                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.esDueno && uiState.fiadoActivo) {
                            Button(
                                onClick = viewModel::abrirSelectorClienteParaCredito,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.acento)
                            ) {
                                Icon(
                                    FeatherIcons.UserPlus,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "Habilitar cliente",
                                    style = EstiloApple.auxiliar.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = viewModel::recargarLista,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Icon(
                                FeatherIcons.RefreshCw,
                                contentDescription = null,
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Actualizar",
                                style = EstiloApple.auxiliar.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoTitulo
                                )
                            )
                        }
                        if (uiState.esDueno) {
                            Surface(
                                onClick = onIrAConfigFiado,
                                shape = CircleShape,
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        FeatherIcons.Settings,
                                        contentDescription = "Configuración del fiado",
                                        tint = EstiloApple.textoSecundario,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!uiState.cargandoConfig && !uiState.fiadoActivo) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoSubbloque),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        FeatherIcons.CreditCard,
                                        contentDescription = null,
                                        tint = EstiloApple.textoSecundario,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "El fiado está apagado en esta sede",
                                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold),
                                        color = EstiloApple.textoTitulo
                                    )
                                    Text(
                                        text = "Tu punto de venta cobra 100 % al contado (modo cadena). " +
                                            "Si manejas botica con crédito, actívalo desde aquí.",
                                        style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                                    )
                                }
                            }
                            if (uiState.esDueno) {
                                Button(
                                    onClick = onIrAConfigFiado,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EstiloApple.acento
                                    )
                                ) {
                                    Text(
                                        text = "Activar fiado",
                                        style = EstiloApple.auxiliar.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaResumenCartera(
                        titulo = "Total por cobrar",
                        valor = money(uiState.totalPorCobrarCentimos),
                        resaltarRojo = false,
                        modifier = Modifier.weight(1f)
                    )
                    TarjetaResumenCartera(
                        titulo = "Con deuda hoy",
                        valor = uiState.deudas.size.toString(),
                        resaltarRojo = false,
                        modifier = Modifier.weight(1f)
                    )
                    val vencidas = uiState.contarVencidas(ahoraMs)
                    TarjetaResumenCartera(
                        titulo = "Cuentas vencidas",
                        valor = vencidas.toString(),
                        resaltarRojo = vencidas > 0,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoCampo)
                            .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SegmentoCartera(
                            etiqueta = "Con deuda (${uiState.deudas.size})",
                            activo = uiState.pestanaActiva == PestanaCartera.CON_DEUDA,
                            onClick = { viewModel.cambiarPestana(PestanaCartera.CON_DEUDA) }
                        )
                        SegmentoCartera(
                            etiqueta = "Con crédito (${uiState.cuentasConCredito.size})",
                            activo = uiState.pestanaActiva == PestanaCartera.CON_CREDITO,
                            onClick = { viewModel.cambiarPestana(PestanaCartera.CON_CREDITO) }
                        )
                    }

                    BuscadorApple(
                        texto = uiState.busqueda,
                        onTextoCambiado = viewModel::actualizarBusqueda,
                        marcador = "Buscar por nombre o DNI / RUC...",
                        suppressSystemIme = true,
                        colorPista = EstiloApple.fondoTarjeta,
                        modifier = Modifier.weight(1f)
                    )
                }

                val filtradas = uiState.cuentasVisible
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        uiState.cargandoLista -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                                color = EstiloApple.acento
                            )
                        }

                        uiState.errorLista != null -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                FeatherIcons.AlertCircle,
                                contentDescription = null,
                                tint = EstiloApple.rojo,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = uiState.errorLista ?: "No se pudo leer Cuentas por cobrar.",
                                style = EstiloApple.cuerpo.copy(color = EstiloApple.rojo)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = viewModel::recargarLista,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Reintentar")
                            }
                        }

                        filtradas.isEmpty() -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                FeatherIcons.CheckCircle,
                                contentDescription = null,
                                tint = EstiloApple.verde,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when {
                                    uiState.busqueda.isNotBlank() -> "Sin resultados para «${uiState.busqueda}»"
                                    uiState.pestanaActiva == PestanaCartera.CON_CREDITO -> "Aún no hay clientes con crédito autorizado"
                                    else -> "Ningún cliente tiene saldo pendiente"
                                },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    uiState.busqueda.isNotBlank() ->
                                        "Prueba buscando otro nombre o número de documento."
                                    uiState.pestanaActiva == PestanaCartera.CON_CREDITO && uiState.esDueno && uiState.fiadoActivo ->
                                        "Usa «Habilitar cliente» para autorizar quién puede llevar fiado y definir su límite."
                                    uiState.fiadoActivo ->
                                        "Cuando vendas con «Fiar a cuenta» en caja, aquí verás cuánto debe cada cliente y podrás registrar sus abonos."
                                    else ->
                                        "El módulo está apagado: tus ventas siguen al contado."
                                },
                                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                            )
                        }

                        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(filtradas, key = { _, c -> c.clienteId }) { idx, cta ->
                                FilaDeudor(
                                    cta = cta,
                                    ahoraMs = ahoraMs,
                                    money = ::money,
                                    onClick = { viewModel.seleccionarCuenta(cta) }
                                )
                                if (idx < filtradas.lastIndex) {
                                    HorizontalDivider(
                                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.mostrarSelectorCliente) {
        DialogoSelectorClienteCredito(
            busqueda = uiState.busquedaSelectorCliente,
            clientes = uiState.clientesDirectorioFiltrados,
            onBusquedaChange = viewModel::actualizarBusquedaSelectorCliente,
            onSeleccionar = viewModel::abrirCuentaDeClienteDirectorio,
            onCerrar = viewModel::cerrarSelectorClienteParaCredito
        )
    }
}

@Composable
private fun SegmentoCartera(
    etiqueta: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (activo) EstiloApple.segmentoActivo else Color.Transparent)
            .then(
                if (activo) Modifier.border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(9.dp))
                else Modifier
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun DialogoSelectorClienteCredito(
    busqueda: String,
    clientes: List<ClienteFarmacia>,
    onBusquedaChange: (String) -> Unit,
    onSeleccionar: (ClienteFarmacia) -> Unit,
    onCerrar: () -> Unit
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Habilitar crédito a cliente",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "Elige un cliente registrado para autorizarle fiado y fijar su límite",
                                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { onCerrar() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                FeatherIcons.X,
                                contentDescription = "Cerrar",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        BuscadorApple(
                            texto = busqueda,
                            onTextoCambiado = onBusquedaChange,
                            marcador = "Buscar por nombre o DNI / RUC...",
                            suppressSystemIme = true,
                            colorPista = EstiloApple.fondoPista,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (clientes.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No hay clientes registrados que coincidan. Regístralo primero en CRM o en caja.",
                                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(clientes, key = { it.id.ifBlank { it.numeroDocumento } }) { cli ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSeleccionar(cli) }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cli.nombre,
                                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                            color = EstiloApple.textoTitulo,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cli.tipoDocumento} · ${cli.numeroDocumento}",
                                            style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                                        )
                                    }
                                    Icon(
                                        FeatherIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = EstiloApple.textoMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                HorizontalDivider(
                                    color = EstiloApple.bordeSubbloque,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaResumenCartera(
    titulo: String,
    valor: String,
    resaltarRojo: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
            )
            Text(
                text = valor,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (resaltarRojo) EstiloApple.rojo else EstiloApple.textoTitulo
            )
        }
    }
}

@Composable
private fun FilaDeudor(
    cta: CuentaCorriente,
    ahoraMs: Long,
    money: (Long) -> String,
    onClick: () -> Unit
) {
    val vencida = cta.saldoCentimos > 0L && cta.proximoVencimientoMs in 1..ahoraMs
    val diasTexto = remember(cta.proximoVencimientoMs, ahoraMs, cta.saldoCentimos) {
        when {
            cta.saldoCentimos <= 0L -> if (cta.permiteFiado) "Crédito habilitado · Sin deuda" else "Sin deuda"
            cta.proximoVencimientoMs <= 0L -> ""
            else -> {
                val diffDias = ((cta.proximoVencimientoMs - ahoraMs) / 86_400_000L).toInt()
                when {
                    diffDias < 0 -> "Vencida hace ${-diffDias} d"
                    diffDias == 0 -> "Vence hoy"
                    else -> "Vence en $diffDias d"
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = cta.nombreCliente.ifBlank { cta.numeroDocumento },
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                if (cta.numeroDocumento.isNotBlank()) append(cta.numeroDocumento)
                if (diasTexto.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(diasTexto)
                }
            }
            Text(
                text = meta,
                style = EstiloApple.auxiliar.copy(
                    color = if (vencida) EstiloApple.rojo else EstiloApple.textoSecundario,
                    fontWeight = if (vencida) FontWeight.SemiBold else FontWeight.Normal
                )
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = money(cta.saldoCentimos),
                style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = if (vencida) EstiloApple.rojo else EstiloApple.textoTitulo
            )
            Icon(
                FeatherIcons.ChevronRight,
                contentDescription = null,
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DetalleCuentaPorCobrar(
    cuenta: CuentaCorriente,
    movimientos: List<MovimientoCuentaCorriente>,
    cargando: Boolean,
    error: String?,
    esDueno: Boolean,
    mostrarAbono: Boolean,
    guardandoCredito: Boolean,
    metodosAbono: List<Pair<String, String>>,
    simboloMoneda: String,
    onVolver: () -> Unit,
    onToggleAbono: () -> Unit,
    onRegistrarAbono: suspend (Long, String, String) -> Result<Unit>,
    onGuardarCreditoCliente: suspend (Boolean, Long, Int) -> Result<Unit>
) {
    fun money(centimos: Long): String =
        "$simboloMoneda ${
            String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(centimos))
        }"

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
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoTarjeta)
                                .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                .clickable { onVolver() },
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
                                text = cuenta.nombreCliente.ifBlank { cuenta.numeroDocumento },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "Cuenta corriente · ${cuenta.numeroDocumento}",
                                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                            )
                        }
                    }

                    if (cuenta.saldoCentimos > 0L) {
                        Button(
                            onClick = onToggleAbono,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EstiloApple.acento
                            )
                        ) {
                            Text(
                                text = if (mostrarAbono) "Cerrar abono" else "Registrar abono",
                                style = EstiloApple.cuerpo.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "DEUDA ACTUAL EN ESTA SEDE",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        color = EstiloApple.textoMuted
                                    )
                                )
                                Text(
                                    text = money(cuenta.saldoCentimos),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (cuenta.saldoCentimos > 0L) {
                                        EstiloApple.textoTitulo
                                    } else {
                                        EstiloApple.verde
                                    }
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (cuenta.limiteCentimos > 0L) {
                                        "Límite: ${money(cuenta.limiteCentimos)}"
                                    } else {
                                        "Límite: Sin tope"
                                    },
                                    style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                                )
                                Text(
                                    text = "Plazo: ${cuenta.plazoDias} días",
                                    style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
                                )
                            }
                        }
                    }

                    if (mostrarAbono && cuenta.saldoCentimos > 0L) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(20.dp)) {
                                ContenidoRegistroAbono(
                                    nombreCliente = cuenta.nombreCliente,
                                    numeroDocumento = cuenta.numeroDocumento,
                                    saldoCentimos = cuenta.saldoCentimos,
                                    limiteCentimos = cuenta.limiteCentimos,
                                    proximoVencimientoMs = cuenta.proximoVencimientoMs,
                                    metodosAbono = metodosAbono,
                                    simboloMoneda = simboloMoneda,
                                    onRegistrarAbono = onRegistrarAbono
                                )
                            }
                        }
                    }

                    if (esDueno) {
                        BloqueCreditoCliente(
                            cuenta = cuenta,
                            guardando = guardandoCredito,
                            simboloMoneda = simboloMoneda,
                            onGuardar = onGuardarCreditoCliente
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "HISTORIAL DE MOVIMIENTOS",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = EstiloApple.textoMuted
                                ),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                            when {
                                cargando -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                }

                                error != null -> Text(
                                    text = error,
                                    style = EstiloApple.auxiliar.copy(color = EstiloApple.rojo),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )

                                movimientos.isEmpty() -> Text(
                                    text = "Aún no hay cargos ni abonos registrados en esta cuenta.",
                                    style = EstiloApple.auxiliar.copy(color = EstiloApple.textoMuted),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                )

                                else -> movimientos.forEachIndexed { i, mov ->
                                    FilaMovimiento(mov = mov, money = ::money)
                                    if (i < movimientos.lastIndex) {
                                        HorizontalDivider(
                                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                                            thickness = 0.5.dp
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
}

@Composable
private fun FilaMovimiento(
    mov: MovimientoCuentaCorriente,
    money: (Long) -> String
) {
    val esCargo = mov.tipo == CuentaCorrienteContrato.MOV_CARGO
    val fecha = remember(mov.fechaMs) {
        if (mov.fechaMs > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(mov.fechaMs))
        } else {
            ""
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val titulo = when {
                esCargo && mov.numeroVenta.isNotBlank() -> "Compra fiada · Venta #${mov.numeroVenta}"
                esCargo -> "Compra fiada"
                else -> "Abono (${mov.metodoNombre.ifBlank { "Pago" }})"
            }
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo
            )
            Text(
                text = "$fecha · Saldo luego: ${money(mov.saldoPosteriorCentimos)}",
                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
            )
        }
        Text(
            text = (if (esCargo) "+" else "-") + money(mov.montoCentimos),
            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = if (esCargo) EstiloApple.rojo else EstiloApple.verde
        )
    }
}

@Composable
private fun BloqueCreditoCliente(
    cuenta: CuentaCorriente,
    guardando: Boolean,
    simboloMoneda: String,
    onGuardar: suspend (permiteFiado: Boolean, limiteCentimos: Long, plazoDias: Int) -> Result<Unit>
) {
    val alcance = rememberCoroutineScope()
    var permite by remember(cuenta.clienteId, cuenta.version, cuenta.permiteFiado) {
        mutableStateOf(cuenta.permiteFiado)
    }
    var limiteTexto by remember(cuenta.clienteId, cuenta.version, cuenta.limiteCentimos) {
        mutableStateOf(
            if (cuenta.limiteCentimos > 0L) {
                val m = cuenta.limiteCentimos / 100.0
                if (m == m.toInt().toDouble()) m.toInt().toString()
                else String.format(Locale.US, "%.2f", m)
            } else {
                ""
            }
        )
    }
    var plazoTexto by remember(cuenta.clienteId, cuenta.version, cuenta.plazoDias) {
        mutableStateOf(cuenta.plazoDias.toString())
    }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var esError by remember { mutableStateOf(false) }

    val plazoValido = !permite || (plazoTexto.toIntOrNull()?.let { it >= 1 } == true)
    val botonHabilitado = !guardando && plazoValido

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = "CRÉDITO DE ESTE CLIENTE (SOLO DUEÑO)",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = EstiloApple.textoMuted
                ),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            FilaInterruptor(
                etiqueta = "Puede llevar fiado",
                detalle = if (permite) "El cajero puede usar «Fiar a cuenta» con este cliente" else "Solo paga al contado",
                activo = permite,
                onToggle = { if (!guardando) permite = !permite }
            )
            val focoLimiteCli = remember { FocusRequester() }
            val focoPlazoCli = remember { FocusRequester() }
            Row(
                modifier = Modifier
                    .alpha(if (permite) 1f else 0.45f)
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FDTextField(
                    value = limiteTexto,
                    onValueChange = {
                        limiteTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            .replace(',', '.')
                    },
                    label = "LÍMITE ($simboloMoneda)",
                    placeholder = "Sin tope",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    enabled = permite && !guardando,
                    focusRequester = focoLimiteCli,
                    alSiguiente = { focoPlazoCli.requestFocus() },
                    mostrarLimpiar = true,
                    modifier = Modifier.weight(1f)
                )
                FDTextField(
                    value = plazoTexto,
                    onValueChange = { plazoTexto = it.filter { c -> c.isDigit() }.take(3) },
                    label = "PLAZO (DÍAS)",
                    placeholder = "15",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    enabled = permite && !guardando,
                    focusRequester = focoPlazoCli,
                    mostrarLimpiar = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        mensaje = null
                        alcance.launch {
                            val lim = CuentaCorrienteReglas.centimosDesdeMonto(
                                limiteTexto.toDoubleOrNull() ?: 0.0
                            )
                            val pla = plazoTexto.toIntOrNull()?.coerceAtLeast(1) ?: 15
                            val r = onGuardar(permite, lim, pla)
                            esError = r.isFailure
                            mensaje = if (r.isSuccess) {
                                "Crédito del cliente guardado."
                            } else {
                                r.exceptionOrNull()?.message ?: "No se pudo guardar."
                            }
                        }
                    },
                    enabled = botonHabilitado,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EstiloApple.acento,
                        disabledContainerColor = EstiloApple.fondoPista,
                        contentColor = Color.White,
                        disabledContentColor = EstiloApple.textoMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (guardando) "Guardando…" else "Guardar crédito del cliente",
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = if (botonHabilitado) Color.White else EstiloApple.textoMuted
                        )
                    )
                }
                if (mensaje != null) {
                    Text(
                        text = mensaje!!,
                        style = EstiloApple.auxiliar.copy(
                            color = if (esError) EstiloApple.rojo else EstiloApple.verde,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}
