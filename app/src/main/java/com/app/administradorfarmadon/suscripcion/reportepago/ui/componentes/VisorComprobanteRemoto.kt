package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

private const val TAG = "VisorComprobanteRemoto"

/**
 * Visor del comprobante adjunto, con el aspecto de iOS.
 *
 * @param url dirección de la imagen del comprobante.
 * @param titulo nombre del bloque.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun VisorComprobanteRemoto(
    url: String,
    titulo: String = "Comprobante registrado",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tieneErrorCarga by remember(url) { mutableStateOf(false) }

    fun abrirEnNavegador() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error abriendo navegador: ${e.message}", e)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = titulo,
                style = EstiloApple.tituloGrupo
            )
            if (url.isNotBlank()) {
                BotonTexto(
                    texto = "Abrir en navegador",
                    onClick = { abrirEnNavegador() }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (url.isBlank()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = EstiloApple.grisIcono,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "No se adjuntó captura de voucher",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            } else if (tieneErrorCarga) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No pudimos cargar el comprobante",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    BotonPastilla(
                        texto = "Abrir en navegador",
                        onClick = { abrirEnNavegador() },
                        principal = true
                    )
                }
            } else {
                SubcomposeAsyncImage(
                    model = url,
                    contentDescription = "Comprobante",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                                color = EstiloApple.acento,
                                size = 32.dp,
                                strokeWidth = 2.2.dp
                            )
                        }
                    },
                    error = {
                        tieneErrorCarga = true
                    }
                )
            }
        }
    }
}
