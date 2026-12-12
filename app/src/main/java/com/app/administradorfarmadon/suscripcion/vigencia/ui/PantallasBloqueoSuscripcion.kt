package com.app.administradorfarmadon.suscripcion.vigencia.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.nucleo.ValidadorEstadoBloqueo
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoManager

/**
 * Pantalla de restricción de suscripción con el aspecto de iOS / iPadOS.
 *
 * Es una tarjeta flotante sobre el fondo gris agrupado (negro puro en modo
 * oscuro, estilo AMOLED): un icono grande, el motivo real del bloqueo, el
 * monto a renovar cuando aplica y una sola acción principal. Nada de gritar:
 * dice qué pasó, qué está protegido y cuál es la salida.
 *
 * Si BRIXO pidió corregir la última constancia, muestra el aviso con el motivo
 * del agente. Si ya hay una constancia en revisión, muestra calma en vez del
 * llamado a reportar: la persona ya cumplió.
 *
 * @param estadoBloqueo causa del bloqueo (vencida, pausa, suspendido, no verificada).
 * @param motivoBloqueo detalle humano del motivo, si existe.
 * @param modalidadPausa modalidad de la pausa comercial, si aplica.
 * @param pausadoDesdeTexto inicio legible de la pausa.
 * @param pausadoHastaTexto fin legible de la pausa programada.
 * @param diasRestantesPausa días que faltan para que termine la pausa.
 * @param fechaVencimientoTexto vencimiento legible del periodo contratado.
 * @param nombreFarmacia nombre de la farmacia en sesión.
 * @param montoARepostar monto a pagar para renovar.
 * @param monedaSimbolo símbolo de la moneda del negocio.
 * @param tieneCorreccionPendiente si BRIXO pidió corregir el comprobante.
 * @param mensajeCorreccion motivo de BRIXO para la corrección.
 * @param enRevision si la última constancia está en revisión por BRIXO.
 * @param puedeReportar si la ventana de pago admite reportar ahora.
 * @param onCerrarSesion cierra la sesión actual.
 * @param cargando si se está verificando el estado.
 * @param onVerificarEstado reintenta verificar la suscripción.
 * @param isDarkMode si se dibuja en tema oscuro.
 */
@Composable
fun PantallaSuscripcionVencida(
    estadoBloqueo: String,
    motivoBloqueo: String,
    modalidadPausa: String,
    pausadoDesdeTexto: String,
    pausadoHastaTexto: String,
    diasRestantesPausa: Long,
    fechaVencimientoTexto: String = "",
    nombreFarmacia: String = "",
    montoARepostar: Double? = null,
    monedaSimbolo: String = "",
    tieneCorreccionPendiente: Boolean = false,
    mensajeCorreccion: String = "",
    enRevision: Boolean = false,
    puedeReportar: Boolean = true,
    onCerrarSesion: () -> Unit,
    cargando: Boolean = false,
    onVerificarEstado: () -> Unit = {},
    isDarkMode: Boolean = com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme.isDark
) {
    val (titulo, mensaje) = when (estadoBloqueo) {
        "PAUSADO" -> {
            val detalle = when {
                modalidadPausa == "PROGRAMADA" && pausadoHastaTexto.isNotBlank() ->
                    "Tu farmacia está en pausa hasta el $pausadoHastaTexto."
                pausadoDesdeTexto.isNotBlank() ->
                    "Tu farmacia está en pausa desde el $pausadoDesdeTexto."
                else -> "Tu farmacia está en pausa comercial."
            }
            "Servicio en pausa" to detalle
        }
        "SUSPENDIDO" -> "Servicio suspendido" to
            "Contacta a soporte para reactivar tu acceso."
        ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO -> "No pudimos verificar tu suscripción" to
            "Revisa tu conexión y vuelve a intentar."
        else -> "Renueva tu suscripción" to if (fechaVencimientoTexto.isNotBlank()) {
            "Tu periodo terminó el $fechaVencimientoTexto."
        } else {
            "Tu periodo contratado terminó."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 12.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 28.dp)
            ) {
                Text(
                    text = titulo,
                    color = FDColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 32.sp
                )

                Text(
                    text = mensaje,
                    color = FDColors.TextSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                // CÓMO PAGAR (R18): antes de pedir la constancia, la persona ve en el mismo
                // lugar cuánto es. El detalle de cuentas vive dentro del diálogo de reporte
                // que abre el botón de esta misma tarjeta: sin duplicar la lista aquí.
                if (estadoBloqueo != ValidadorEstadoBloqueo.ESTADO_PAUSADO &&
                    estadoBloqueo != ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO &&
                    puedeReportar
                ) {
                    if (montoARepostar != null && montoARepostar > 0.0) {
                        // La moneda sale de la configuración viva del contrato (PlanFacturacionInfo
                        // .monedaSimbolo), NUNCA escrita a mano: así un cliente en otra moneda ve
                        // la correcta sin tocar código. Si el símbolo no llegó, se muestra el
                        // número a secas antes que inventar una moneda que no corresponde.
                        val simbolo = monedaSimbolo.trim()
                        val montoTexto = if (simbolo.isNotBlank()) {
                            "$simbolo %,.2f".format(montoARepostar)
                        } else {
                            "%,.2f".format(montoARepostar)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Mensualidad",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                text = montoTexto,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }

                // Acciones
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (tieneCorreccionPendiente) {
                        AvisoCorreccionPendiente(
                            mensajeCorreccion = mensajeCorreccion
                        )
                    } else if (enRevision) {
                        AvisoRevisionEnCurso()
                    }

                    AccionPrimariaBloqueo(
                        estadoBloqueo = estadoBloqueo,
                        cargando = cargando,
                        onVerificarEstado = onVerificarEstado,
                        enRevision = enRevision && !tieneCorreccionPendiente,
                        puedeReportar = puedeReportar,
                        tieneCorreccionPendiente = tieneCorreccionPendiente
                    )

                    BotonTexto(
                        texto = "Cerrar sesión",
                        onClick = onCerrarSesion,
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Pantalla de mensaje de bloqueo genérico (ej. sesión finalizada), con el
 * aspecto de iOS.
 *
 * Si se pasan [textoBoton] y [onBoton], se muestra un botón principal debajo
 * del mensaje y la pantalla espera a que la persona lo toque (nunca se salta
 * sola al login sin dejar leer la causa). Sin botón, es solo informativa.
 *
 * @param titulo Titular del mensaje.
 * @param mensaje Explicación en palabras simples.
 * @param isDarkMode si se dibuja en tema oscuro.
 * @param textoBoton Nombre de la acción, si la hay.
 * @param onBoton Acción, si la hay.
 */
@Composable
fun PantallaMensajeBloqueo(
    titulo: String,
    mensaje: String,
    isDarkMode: Boolean = com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme.isDark,
    textoBoton: String? = null,
    onBoton: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.90f)
                .padding(24.dp),
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.ambar),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = titulo,
                    color = FDColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = mensaje,
                    color = FDColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )

                if (textoBoton != null && onBoton != null) {
                    BotonPastilla(
                        texto = textoBoton,
                        onClick = onBoton,
                        principal = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Acción principal del bloqueo: en vigencia no verificada se ofrece reintentar
 * la verificación (la salida real del caso); en los demás estados, reportar el
 * pago con BRIXO. Si ya hay revisión en curso, el botón dice lo que hace: ver
 * el comprobante enviado, no reportar otro. En pausa comercial con días
 * congelados no se pide pago (tampoco hay monto que mostrar): solo verificar.
 *
 * @param estadoBloqueo     estado resuelto del gate de vigencia.
 * @param cargando          si la verificación está en curso (desactiva el botón).
 * @param onVerificarEstado vuelve a leer el contrato en la central.
 * @param enRevision        si hay constancia en revisión (cambia el texto).
 * @param puedeReportar     si la ventana de pago admite reportar ahora.
 * @param tieneCorreccionPendiente si BRIXO observó la última constancia (mantiene
 *                          el botón de reporte para corregir, aun en pausa).
 */
@Composable
private fun AccionPrimariaBloqueo(
    estadoBloqueo: String,
    cargando: Boolean,
    onVerificarEstado: () -> Unit,
    enRevision: Boolean = false,
    puedeReportar: Boolean = true,
    tieneCorreccionPendiente: Boolean = false
) {
    val esPausado = estadoBloqueo == ValidadorEstadoBloqueo.ESTADO_PAUSADO
    val esSuspendido = estadoBloqueo == ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO
    // Pausa comercial con días congelados: no corresponde pedir pago aunque el
    // contrato esté a 7 días o menos de vencer (puedeReportar == true), porque
    // arriba se oculta el monto y se dice que nada se consume. Solo se deja el
    // reporte cuando hay trámite vivo: corrección observada o revisión en curso.
    val pausaCongeladaSinTramite = esPausado && !enRevision && !tieneCorreccionPendiente
    // Suspendido con contrato aún lejos de vencer: ofrecer reportar es mentir,
    // porque la puerta de pago lo rechazaría fuera de ventana. Se guía a
    // verificar el estado (al levantarse, la pantalla se retira sola).
    // Ver una constancia en revisión o corregir una observada sí se permite:
    // no es un reporte nuevo.
    val suspendidoFueraVentanaSinTramite = esSuspendido && !puedeReportar &&
        !enRevision && !tieneCorreccionPendiente
    val mostrarSoloVerificar = pausaCongeladaSinTramite || suspendidoFueraVentanaSinTramite

    val textoBoton = when {
        estadoBloqueo == ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO ->
            if (cargando) "Verificando..." else "Reintentar"
        mostrarSoloVerificar ->
            if (cargando) "Verificando..." else "Verificar estado"
        tieneCorreccionPendiente -> "Corregir comprobante"
        enRevision -> "Ver mi comprobante"
        else -> "Pagar mensualidad"
    }
    val accion: () -> Unit = if (
        estadoBloqueo == ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO ||
        mostrarSoloVerificar
    ) {
        onVerificarEstado
    } else {
        { ReportarPagoManager.abrirDialogoManual() }
    }

    BotonPastilla(
        texto = textoBoton,
        onClick = accion,
        principal = true,
        habilitado = !cargando,
        cargando = cargando,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Aviso de corrección pedida por BRIXO en la pantalla de bloqueo.
 *
 * Cuando la última constancia está observada, lo dice aquí mismo con el motivo
 * del agente para que la persona no tenga que adivinar por qué toca Reportar
 * Pago. Al tocarlo abre el reporte en modo corrección. Solo se usa donde hay
 * botón de reporte (nunca en verificación no confirmada, donde no lo hay).
 *
 * @param mensajeCorreccion motivo escrito por el agente de BRIXO.
 */
@Composable
private fun AvisoCorreccionPendiente(
    mensajeCorreccion: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "BRIXO pidió corregir tu comprobante",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = FDColors.TextPrimary
        )
        Text(
            text = mensajeCorreccion.ifBlank { "Hay una observación pendiente en tu último reporte." },
            fontSize = 12.5.sp,
            color = FDColors.TextSecondary,
            lineHeight = 17.sp
        )
    }
}

/**
 * Calma cuando la constancia ya está en revisión, en la pantalla de bloqueo.
 *
 * La persona ya cumplió: se lo dice aquí mismo para que no dude si se envió
 * ni sienta que debe reportar de nuevo. Al tocarlo abre el detalle de su
 * constancia. Solo se usa donde hay botón de reporte.
 */
@Composable
private fun AvisoRevisionEnCurso() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.acento.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Tu comprobante está en revisión",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = FDColors.TextPrimary
        )
        Text(
            text = "BRIXO lo está validando. No hace falta enviar otro.",
            fontSize = 12.5.sp,
            color = FDColors.TextSecondary,
            lineHeight = 17.sp
        )
    }
}
