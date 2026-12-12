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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import androidx.compose.foundation.shape.RoundedCornerShape
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView

/** Mapa de confirmación: el pin del centro es la ubicación que se guarda. */
@Composable
fun MiniMapaConfirmacion(
    lat: Double,
    lng: Double,
    direccion: String,
    onLocationManual: (Double, Double) -> Unit,
    error: String? = null,
    modifier: Modifier = Modifier,
    expandirMapa: Boolean = false,
    onEditarClick: (() -> Unit)? = null
) {
    var isUserInteracting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val locationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var isLocating by remember { mutableStateOf(false) }
    var mapaListoParaMontar by remember { mutableStateOf(false) }
    var mapViewInstancia by remember { mutableStateOf<MapView?>(null) }

    // Precalienta la configuración/disco de OSMDroid en Dispatchers.IO y difiere
    // el montaje del AndroidView un instante para que la pantalla abra en <16ms.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val cfg = Configuration.getInstance()
            cfg.userAgentValue = appCtx.packageName
            cfg.load(
                appCtx,
                appCtx.getSharedPreferences("osmdroid", android.content.Context.MODE_PRIVATE)
            )
        }
        delay(80)
        mapaListoParaMontar = true
    }

    DisposableEffect(mapViewInstancia, lifecycleOwner) {
        val mapView = mapViewInstancia
        if (mapView == null) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                mapView.onPause()
            }
        }
    }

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
                // Ubicación actual real (no solo última conocida): getCurrentLocation
                // con alta precisión; fallback a lastLocation si el actual es nulo.
                val actual = runCatching {
                    locationClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).await()
                }.getOrNull() ?: locationClient.lastLocation.await()
                if (actual != null) {
                    onLocationManual(actual.latitude, actual.longitude)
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
    // Al arrancar pide permiso; si ya está concedido abre ubicación actual.
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) irAUbicacionActual() else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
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
        modifier = modifier,
        enter = expandVertically(animationSpec = tween(220)) + fadeIn(),
        exit = shrinkVertically(animationSpec = tween(220)) + fadeOut()
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (error != null) EstiloApple.rojo else EstiloApple.bordeTarjeta
            )
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (expandirMapa) Modifier.weight(1f).heightIn(min = 160.dp)
                            else Modifier.height(170.dp)
                        )
                        .clip(RoundedCornerShape(topStart = EstiloApple.radioTarjeta, topEnd = EstiloApple.radioTarjeta))
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = mapaListoParaMontar,
                        enter = fadeIn(tween(220)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                MapView(ctx).apply {
                                    // MAPNIK cargado: el dark_all de Carto no carga tiles
                                    // y deja el mapa en blanco. Se dimmea con overlay oscuro.
                                    setTileSource(TileSourceFactory.MAPNIK)
                                    this.setBackgroundColor(android.graphics.Color.parseColor("#1C1C1E"))
                                    setMultiTouchControls(true)
                                    controller.setZoom(17.5)
                                    controller.setCenter(OsmGeoPoint(lat, lng))
                                    onResume()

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
                                    mapViewInstancia = this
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
                            },
                            onRelease = { view ->
                                view.onPause()
                                if (mapViewInstancia === view) mapViewInstancia = null
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (!mapaListoParaMontar) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(EstiloApple.fondoTarjeta),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Preparando mapa…",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextTertiary
                            )
                        }
                    }

                    // Vélo oscuro sutil: deja ver calles y pin sobre tema negro.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.18f))
                    )

                    // Animación Apple mientras se posiciona: shimmer sobre el
                    // mapa para no mostrar Lima saltando; entra con fade.
                    if (isLocating) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(EstiloApple.fondoTarjeta.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Ubicándote…",
                                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    }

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
                            CargaApple(
                                size = 18.dp,
                                strokeWidth = 2.dp,
                                color = TokensFarmadon.colores.textoPrincipal
                            )
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = "Mi ubicación", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val tieneDireccion = direccion.isNotBlank()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            error != null -> EstiloApple.rojo
                                            tieneDireccion -> EstiloApple.verde
                                            else -> EstiloApple.ambar
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    error != null -> "UBICACIÓN PENDIENTE"
                                    tieneDireccion -> "UBICACIÓN CONFIRMADA"
                                    else -> "SELECCIONA UBICACIÓN"
                                },
                                style = TokensFarmadon.tipografia.leyenda.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = when {
                                    error != null -> EstiloApple.rojo
                                    tieneDireccion -> EstiloApple.verde
                                    else -> EstiloApple.ambar
                                }
                            )
                        }
                        Text(
                            text = if (tieneDireccion) direccion else "Toca Editar o mueve el mapa",
                            style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = if (error != null) EstiloApple.rojo else TokensFarmadon.colores.textoPrincipal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onEditarClick != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(EstiloApple.fondoPista)
                                .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                                .clickable { onEditarClick() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Editar",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
