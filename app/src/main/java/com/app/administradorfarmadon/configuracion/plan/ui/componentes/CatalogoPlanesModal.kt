package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.plan.datos.PlanCatalogoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.net.URLEncoder
import java.util.Locale

/**
 * Catálogo de planes comerciales de BRIXO, con el aspecto de iOS.
 *
 * Hoja ancha flotante con una tarjeta por plan. El plan en uso se marca con
 * una cápsula verde y su botón queda apagado: nunca se ofrece lo que ya se
 * tiene.
 *
 * @param planes Planes del catálogo oficial.
 * @param planActualNombre Nombre del plan contratado.
 * @param whatsappCobranzas Teléfono publicado por la central BRIXO.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param catalogoError Error al cargar el catálogo, si lo hubo.
 * @param onDismiss Aviso al cerrar la hoja.
 */
@Composable
fun CatalogoPlanesModal(
    planes: List<PlanCatalogoItem>,
    planActualNombre: String,
    whatsappCobranzas: String,
    nombreFarmacia: String,
    rucFarmacia: String,
    catalogoError: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var avisoUpgrade by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxWidth(0.92f)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Cabecera
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconoAjusteApple(
                            icono = Icons.Default.RocketLaunch,
                            color = EstiloApple.purpura
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Catálogo de planes BRIXO",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Elige el plan ideal para escalar la cantidad de locales y herramientas de tu farmacia",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    LineaFina()

                    if (!avisoUpgrade.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = avisoUpgrade.orEmpty(),
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextPrimary
                            )
                        }
                    }

                    // Planes del catálogo
                    if (planes.isEmpty()) {
                        if (catalogoError != null) {
                            // Verdad: el catálogo falló de verdad, no se queda en "cargando".
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = EstiloApple.ambar,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = catalogoError,
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Text(
                                text = "Cargando catálogo oficial de planes desde la central BRIXO...",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            planes.forEach { plan ->
                                val esPlanActual = plan.nombre.equals(planActualNombre, ignoreCase = true)

                                TarjetaPlanCatalogo(
                                    plan = plan,
                                    esPlanActual = esPlanActual,
                                    onSolicitarUpgrade = {
                                        avisoUpgrade = solicitarUpgradeWhatsapp(
                                            context = context,
                                            telefono = whatsappCobranzas,
                                            nombreFarmacia = nombreFarmacia,
                                            rucFarmacia = rucFarmacia,
                                            planActual = planActualNombre,
                                            planDestino = plan.nombre
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Garantía BRIXO
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Las ampliaciones de plan o sucursales se activan en tiempo real sin reiniciar ni perder datos.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de un plan del catálogo, con el aspecto de iOS.
 *
 * @param plan Plan real del catálogo.
 * @param esPlanActual true si es el plan que ya usa la farmacia.
 * @param onSolicitarUpgrade Aviso al pedir el cambio de plan.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun TarjetaPlanCatalogo(
    plan: PlanCatalogoItem,
    esPlanActual: Boolean,
    onSolicitarUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (esPlanActual) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.55f),
                RoundedCornerShape(14.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = plan.nombre,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (esPlanActual) {
                InsigniaCapsula(texto = "En uso", color = EstiloApple.verde)
            } else if (plan.esRecomendado) {
                InsigniaCapsula(texto = "Popular", color = EstiloApple.acento)
            }
        }

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                // El símbolo de moneda sale del plan (país real), nunca escrito a mano.
                text = "${plan.monedaSimbolo} ${String.format(Locale.US, "%.2f", plan.precioMensual)}",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = " / mes",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        LineaFina()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ItemBeneficioPlan("Hasta ${plan.maxSucursales} ${if (plan.maxSucursales == 1) "sucursal incluida" else "sucursales incluidas"}")
            ItemBeneficioPlan(if (plan.diasPrueba > 0) "${plan.diasPrueba} días de bienvenida" else "Activación comercial inmediata")
            ItemBeneficioPlan("Facturación SUNAT en vivo")
            ItemBeneficioPlan("Lotes y Vencimientos DIGEMID")
        }

        Spacer(Modifier.weight(1f))

        if (esPlanActual) {
            BotonPastilla(
                texto = "Plan en uso",
                onClick = {},
                habilitado = false,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            BotonPastilla(
                texto = "Solicitar upgrade",
                onClick = onSolicitarUpgrade,
                principal = plan.esRecomendado,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Una ventaja del plan, con el visto bueno verde de iOS.
 *
 * @param texto Texto de la ventaja.
 */
@Composable
private fun ItemBeneficioPlan(texto: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = EstiloApple.verde,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Abre el chat con la central BRIXO para pedir la ampliación.
 *
 * @return Motivo del fallo, o null si el chat se abrió bien.
 */
private fun solicitarUpgradeWhatsapp(
    context: Context,
    telefono: String,
    nombreFarmacia: String,
    rucFarmacia: String,
    planActual: String,
    planDestino: String
): String? {
    val telLimpio = telefono.replace("+", "").replace(" ", "").replace("-", "")
    if (telLimpio.isBlank()) {
        return "BRIXO aún no publica su canal de contacto"
    }
    return try {
        val msj = "Hola BRIXO, mi farmacia *${nombreFarmacia.ifBlank { "Mi Farmacia" }}* " +
            (if (rucFarmacia.isNotBlank()) "(RUC: *${rucFarmacia}*) " else "") +
            "cuenta con el plan *${planActual}* y deseamos solicitar una actualización al *${planDestino}*. " +
            "Por favor coordinar condiciones y habilitación."
        val url = "https://wa.me/$telLimpio?text=${URLEncoder.encode(msj, "UTF-8")}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        null
    } catch (_: Exception) {
        "No se pudo abrir WhatsApp en este dispositivo"
    }
}
