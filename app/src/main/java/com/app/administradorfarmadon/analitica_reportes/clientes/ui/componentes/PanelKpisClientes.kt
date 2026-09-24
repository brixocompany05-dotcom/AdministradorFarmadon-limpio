package com.app.administradorfarmadon.analitica_reportes.clientes.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.ClientesAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import java.util.Locale

@Composable
fun PanelKpisClientes(
    clientes: ClientesAnalytics,
    periodo: String,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricKpiSaaS(
            titulo = "TOTAL ATENCIONES",
            valor = "${clientes.totalClientesAtendidos}",
            tag = "En $periodo",
            icono = Icons.Default.Groups,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "IDENTIFICADOS",
            valor = "${clientes.clientesIdentificados}",
            tag = "Con DNI o RUC",
            icono = Icons.Default.Person,
            colorValor = if (clientes.clientesIdentificados > 0) FDColors.Primary else FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "ANÓNIMOS",
            valor = "${clientes.clientesAnonimos}",
            tag = "Consumidor Final",
            icono = Icons.Default.PersonOutline,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "TICKET PROMEDIO",
            valor = "${sim} %.2f".format(Locale.US, clientes.ticketPromedioCliente),
            tag = "Neto por compra",
            icono = Icons.Default.Receipt,
            modifier = Modifier.weight(1f)
        )
    }
}
