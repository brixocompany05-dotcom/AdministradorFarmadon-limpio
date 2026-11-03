package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView

/** Mapa de confirmación: el pin del centro es la ubicación que se guarda. */
@Composable
fun MiniMapaConfirmacion(
    lat: Double,
    lng: Double,
    direccion: String,
    onLocationManual: (Double, Double) -> Unit
) {
    var isUserInteracting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var isLocating by remember { mutableStateOf(false) }

    fun irAUbicacionActual() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            // Se asume que el launcher está definido más abajo o lo definimos aquí arriba
            return
        }

        isLocating = true
        scope.launch {
            try {
                val location = locationClient.lastLocation.await()
                if (location != null) {
                    onLocationManual(location.latitude, location.longitude)
                } else {
                    Toast.makeText(context, "No se pudo detectar el GPS. Actívalo e intenta de nuevo.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.w("FARMADON_UI", "Error GPS: ${e.message}")
            } finally {
                isLocating = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            irAUbicacionActual()
        }
    }

    // Re-definimos la función para que use el launcher que ahora sí conoce
    val irAUbicacionActualWithPermission = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            irAUbicacionActual()
        }
    }

    AnimatedVisibility(
        visible = true,
        enter = expandVertically(animationSpec = tween(220)) + fadeIn(),
        exit = shrinkVertically(animationSpec = tween(220)) + fadeOut()
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = TokensFarmadon.colores.superficieElevada,
            shape = TokensFarmadon.formas.grande,
            border = androidx.compose.foundation.BorderStroke(1.dp, TokensFarmadon.colores.bordeSutil)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(TokensFarmadon.formas.grande)
                ) {
                    AndroidView(
                        factory = { context ->
                            Configuration.getInstance().userAgentValue = context.packageName
                            MapView(context).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(17.5)

                                setOnTouchListener { v, event ->
                                    when (event.action) {
                                        MotionEvent.ACTION_DOWN -> {
                                            isUserInteracting = true
                                            v.parent.requestDisallowInterceptTouchEvent(true)
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            isUserInteracting = false
                                            v.parent.requestDisallowInterceptTouchEvent(false)
                                            val center = this.mapCenter
                                            onLocationManual(center.latitude, center.longitude)
                                            v.performClick()
                                        }
                                    }
                                    false
                                }

                                addMapListener(object : MapListener {
                                    override fun onScroll(event: ScrollEvent?): Boolean = true
                                    override fun onZoom(event: ZoomEvent?): Boolean {
                                        if (isUserInteracting) {
                                            val center = mapCenter
                                            onLocationManual(center.latitude, center.longitude)
                                        }
                                        return true
                                    }
                                })
                            }
                        },
                        update = { view ->
                            if (!isUserInteracting) {
                                val currentCenter = view.mapCenter
                                val targetPoint = OsmGeoPoint(lat, lng)
                                val latDiff = Math.abs(currentCenter.latitude - lat)
                                val lngDiff = Math.abs(currentCenter.longitude - lng)
                                if (latDiff > 0.00001 || lngDiff > 0.00001) {
                                    view.controller.animateTo(targetPoint)
                                }
                            }
                            view.onResume()
                        },
                        onRelease = { view -> view.onPause() },
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp, 4.dp)
                                    .background(TokensFarmadon.colores.textoPrincipal.copy(alpha = 0.3f), CircleShape)
                            )
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Punto central",
                                tint = TokensFarmadon.colores.estadoExito,
                                modifier = Modifier
                                    .size(40.dp)
                                    .graphicsLayer {
                                        val scale = if (isUserInteracting) 1.2f else 1.0f
                                        scaleX = scale
                                        scaleY = scale
                                        translationY = if (isUserInteracting) -10f else 0f
                                    }
                            )
                        }
                    }

                    // Botón de mi ubicación actual flotante
                    SmallFloatingActionButton(
                        onClick = { irAUbicacionActualWithPermission() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        containerColor = TokensFarmadon.colores.superficieElevada,
                        contentColor = TokensFarmadon.colores.textoPrincipal,
                        shape = CircleShape
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TokensFarmadon.colores.textoPrincipal)
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = "Mi ubicación", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Column(modifier = Modifier.padding(12.dp)) {
                    Surface(
                        color = TokensFarmadon.colores.estadoExito.copy(alpha = 0.1f),
                        shape = TokensFarmadon.formas.completa
                    ) {
                        Text(
                            "UBICACIÓN CONFIRMADA",
                            style = TokensFarmadon.tipografia.leyenda.copy(fontWeight = FontWeight.Bold),
                            color = TokensFarmadon.colores.estadoExito,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        direccion,
                        style = TokensFarmadon.tipografia.cuerpoPequeno,
                        color = TokensFarmadon.colores.textoPrincipal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
