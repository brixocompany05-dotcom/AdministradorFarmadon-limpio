package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EtiquetasPendientesSede
import kotlinx.coroutines.launch

/**
 * Tanda de etiquetas pendientes de TODA la sede, resuelta en un solo toque.
 *
 * Vive en el panel de alertas porque es parte del trabajo de la mañana: los
 * precios que cambiaron dejan etiquetas por reimprimir, y aquí salen todas
 * juntas en un único trabajo de impresión en vez de entrar ficha por ficha.
 * El número que se ve y el papel que sale son la MISMA regla
 * ([ImpresionEtiquetas.pedidosDePendientes]): nunca se promete una etiqueta que
 * no se va a imprimir.
 *
 * Si la lectura de la sede falla, se muestra la causa real con su reintento
 * (R19/R28); nunca se disfraza de "no hay etiquetas pendientes".
 *
 * @param estado Tanda vigente: cargando, fichas con avisos y causa de falla.
 * @param onReintentar Vuelve a leer la sede después de una falla.
 * @param onMarcarImpresas Cierra los avisos de las fichas que acaban de salir.
 */
@Composable
fun AccionEtiquetasPendientes(
    estado: EtiquetasPendientesSede,
    onReintentar: () -> Unit,
    onMarcarImpresas: (List<MoldeProductos>) -> Unit
) {
    // Una sola lectura de la regla: cuántas etiquetas vigentes hay y de qué fichas.
    val tandas = estado.fichas
        .map { ficha -> ficha to ImpresionEtiquetas.pedidosDePendientes(ficha) }
        .filter { it.second.isNotEmpty() }
    val pedidos = tandas.flatMap { it.second }
    val error = estado.error
    val porMarcar = estado.impresasSinMarcar

    // El papel ya salió: lo que falta es cerrar los avisos, no reimprimir.
    if (porMarcar != null) {
        AvisoEtiquetasSinMarcar(
            causa = error?.causa.orEmpty(),
            siguientePaso = error?.siguientePaso.orEmpty(),
            cargando = estado.cargando,
            onMarcar = { onMarcarImpresas(porMarcar) }
        )
        return
    }

    if (error != null && pedidos.isEmpty()) {
        AvisoEtiquetasSinLeer(
            causa = error.causa,
            siguientePaso = error.siguientePaso,
            onReintentar = onReintentar
        )
        return
    }
    if (pedidos.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imprimiendo by remember { mutableStateOf(false) }
    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val tieneImpresoraAsignada = estadoImpresora.tieneImpresoraAsignada

    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Print,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Etiquetas por reimprimir",
                        style = FDType.Caption.copy(
                            fontSize = 10.5.sp,
                            color = FDColors.TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (tandas.size == 1) {
                            "${pedidos.size} etiqueta en 1 producto"
                        } else {
                            "${pedidos.size} etiquetas en ${tandas.size} productos"
                        },
                        style = FDType.Body.copy(fontSize = 12.5.sp, color = FDColors.TextPrimary)
                    )
                }
            }

            if (error != null) {
                Text(
                    text = error.siguientePaso,
                    style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Error)
                )
            }

            BotonPastilla(
                texto = if (!tieneImpresoraAsignada) {
                    "Sin impresora"
                } else {
                    "Imprimir todas las etiquetas pendientes (${pedidos.size})"
                },
                onClick = {
                    if (imprimiendo || !tieneImpresoraAsignada || pedidos.isEmpty()) return@BotonPastilla
                    imprimiendo = true
                    scope.launch {
                        try {
                            when (val resultado = ImpresionEtiquetas.imprimir(context, pedidos)) {
                                is ImpresionEtiquetas.Resultado.Ok ->
                                    onMarcarImpresas(tandas.map { it.first })

                                is ImpresionEtiquetas.Resultado.Fallo ->
                                    android.widget.Toast.makeText(
                                        context, resultado.mensaje.take(140),
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()

                                is ImpresionEtiquetas.Resultado.Sistema ->
                                    android.widget.Toast.makeText(
                                        context,
                                        "Conecta tu impresora Bluetooth para imprimir las etiquetas.",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                            }
                        } finally {
                            imprimiendo = false
                        }
                    }
                },
                principal = true,
                habilitado = !imprimiendo && tieneImpresoraAsignada && !estado.cargando,
                cargando = imprimiendo,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Aviso de etiquetas que ya salieron por la impresora pero no se pudieron marcar.
 *
 * Reintenta SOLO el marcado de los avisos: volver a imprimir gastaría papel por
 * un fallo que no es de la impresora. La causa real se muestra tal cual (R28).
 *
 * @param causa Qué pasó, en palabras de persona.
 * @param siguientePaso Qué puede hacer ahora.
 * @param cargando true mientras el reintento va en viaje.
 * @param onMarcar Reintenta cerrar los avisos de la tanda ya impresa.
 */
@Composable
private fun AvisoEtiquetasSinMarcar(
    causa: String,
    siguientePaso: String,
    cargando: Boolean,
    onMarcar: () -> Unit
) {
    Surface(
        color = FDColors.Warning.copy(alpha = 0.10f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Las etiquetas salieron, pero no se pudieron marcar como impresas",
                style = FDType.BodySmall.copy(color = FDColors.TextPrimary, fontWeight = FontWeight.Bold)
            )
            if (causa.isNotBlank()) {
                Text(
                    text = causa,
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                )
            }
            if (siguientePaso.isNotBlank()) {
                Text(
                    text = siguientePaso,
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                )
            }
            BotonPastilla(
                texto = "Marcar como impresas",
                onClick = onMarcar,
                destacado = true,
                habilitado = !cargando,
                cargando = cargando
            )
        }
    }
}

/**
 * Aviso honesto cuando la tanda de etiquetas no se pudo leer.
 *
 * Muestra la causa real en palabras simples y el botón para volver a intentar,
 * en vez de dejar el panel sin la acción y sin explicación.
 *
 * @param causa Qué pasó, en palabras de persona.
 * @param siguientePaso Qué puede hacer ahora.
 * @param onReintentar Vuelve a pedir la tanda.
 */
@Composable
private fun AvisoEtiquetasSinLeer(
    causa: String,
    siguientePaso: String,
    onReintentar: () -> Unit
) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = causa,
                style = FDType.BodySmall.copy(color = FDColors.TextPrimary, fontWeight = FontWeight.Bold)
            )
            Text(
                text = siguientePaso,
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
            )
            BotonPastilla(
                texto = "Reintentar",
                onClick = onReintentar,
                destacado = true
            )
        }
    }
}
