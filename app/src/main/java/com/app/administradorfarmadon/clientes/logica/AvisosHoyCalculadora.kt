package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.AvisoHoy
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.TipoAvisoHoy
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import java.util.Locale

/**
 * Calculadora pura de «Por avisar hoy» en CRM y Fidelización (JVM, sin Android ni Firestore).
 *
 * El único aviso automático es el fiado vencido: una deuda real de cuenta
 * corriente con saldo pendiente y vencimiento ya pasado. Nada se infiere de
 * hábitos de compra: ningún seguimiento por tratamiento crónico va a salir de
 * aquí sin un programa explícito del farmacéutico con consentimiento del
 * paciente. El teléfono sale del directorio por documento para abrir WhatsApp
 * manualmente; sin teléfono el aviso queda visible para cargar el contacto.
 */
object AvisosHoyCalculadora {

    private const val DIA_MS = 86_400_000L
    private const val MAX_AVISOS = 20

    fun calcular(
        directorio: List<ClienteFarmacia>,
        cuentas: List<CuentaCorriente>,
        ahoraMs: Long,
        sedeNombre: String,
        simboloMoneda: String,
        codigoPaisTelefono: String = "51"
    ): List<AvisoHoy> {
        val telPorDocumento = directorio
            .filter { it.telefono.isNotBlank() }
            .associateBy { soloDigitos(it.numeroDocumento) }

        // Una persona, un aviso: si una cuenta vencida ya cubre a este
        // cliente, no se repite. La más vencida manda en el orden.
        val vistas = mutableSetOf<String>()
        return cuentas
            .filter { CuentaCorrienteReglas.estaVencida(it, ahoraMs) }
            .sortedBy { it.proximoVencimientoMs }
            .mapNotNull { cuenta ->
                val documentoDigitos = soloDigitos(cuenta.numeroDocumento)
                if (documentoDigitos.isBlank() || !vistas.add(documentoDigitos)) {
                    return@mapNotNull null
                }
                val diasVencido = ((ahoraMs - cuenta.proximoVencimientoMs) / DIA_MS).toInt()
                val nombre = cuenta.nombreCliente.ifBlank { "Cliente" }
                val saldo = CuentaCorrienteReglas.montoDesdeCentimos(cuenta.saldoCentimos)
                val montoTexto = "$simboloMoneda ${String.format(Locale.US, "%,.2f", saldo)}"
                val detalle = if (diasVencido <= 0) {
                    "Fiado vencido hoy · debe $montoTexto"
                } else if (diasVencido == 1) {
                    "Fiado vencido hace 1 día · debe $montoTexto"
                } else {
                    "Fiado vencido hace $diasVencido días · debe $montoTexto"
                }
                AvisoHoy(
                    id = "fiado_vencido_${cuenta.clienteId}",
                    tipo = TipoAvisoHoy.FIADO_VENCIDO,
                    nombre = nombre,
                    documento = documentoDigitos,
                    telefono = normalizarTelefono(
                        telPorDocumento[documentoDigitos]?.telefono.orEmpty(),
                        codigoPaisTelefono
                    ),
                    detalle = detalle,
                    dias = diasVencido,
                    mensajeWhatsApp = "Hola, $nombre: te escribe $sedeNombre. " +
                        "Tu fiado de $montoTexto venció" +
                        if (diasVencido > 0) " hace $diasVencido días." else " hoy." +
                        " ¿Te ayudamos a dejarlo al día?"
                )
            }
            .take(MAX_AVISOS)
    }

    private fun soloDigitos(texto: String): String = texto.filter { it.isDigit() }

    private fun normalizarTelefono(telefono: String, codigoPaisTelefono: String): String {
        val digitos = soloDigitos(telefono)
        return if (digitos.length == 9 && codigoPaisTelefono.isNotBlank()) {
            codigoPaisTelefono + digitos
        } else {
            digitos
        }
    }
}
