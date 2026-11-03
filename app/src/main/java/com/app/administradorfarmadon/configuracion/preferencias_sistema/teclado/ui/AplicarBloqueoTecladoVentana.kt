package com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.datos.TecladoPrefs
import java.util.WeakHashMap

/**
 * Guardián Padre (SSOT R25) que gobierna la visibilidad del teclado táctil en pantalla
 * en toda la aplicación (Login, Registro, POS, Inventario, Configuración y todos los diálogos).
 *
 * Funcionamiento 100% automático:
 * - Observa [TecladoPrefs.bloquearTecladoFlow], que se activa en tiempo real únicamente
 *   cuando hay un teclado físico real (USB o Bluetooth) conectado al dispositivo.
 * - Mientras el teclado físico está conectado (`bloquear == true`), aplica `FLAG_ALT_FOCUSABLE_IM`
 *   y `SOFT_INPUT_STATE_ALWAYS_HIDDEN` tanto a la ventana actual como a todas las ventanas y
 *   diálogos abiertos del proceso. Así el campo de texto conserva su cursor y recibe todas las
 *   teclas físicas con normalidad, pero el teclado táctil jamás salta en pantalla.
 * - En el instante en que el teclado físico se desconecta (`bloquear == false`), libera las
 *   banderas en todas las ventanas activas para que el teclado táctil vuelva a salir al tocar
 *   cualquier campo de texto.
 */
@Composable
fun AplicarBloqueoTecladoVentana() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration.keyboard, configuration.hardKeyboardHidden) {
        TecladoPrefs.init(context)
        TecladoPrefs.reevaluarDispositivos()
    }

    val bloquear by TecladoPrefs.bloquearTecladoFlow.collectAsState()
    val view = LocalView.current

    DisposableEffect(bloquear, view) {
        sincronizarTodasLasVentanas(view, context, bloquear)

        val ventanaLocal = view.obtenerVentana()
        val decor = ventanaLocal?.decorView ?: view.rootView
        val observer = decor.viewTreeObserver

        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            if (TecladoPrefs.bloquearTecladoFlow.value) {
                sincronizarTodasLasVentanas(view, context, true)
            }
        }

        val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, _ ->
            if (TecladoPrefs.bloquearTecladoFlow.value) {
                view.post { sincronizarTodasLasVentanas(view, context, true) }
            }
        }

        // Cuando se abre cualquier Dialog o AlertDialog, la ventana principal cambia de foco:
        // en ese mismo instante sincronizamos todas las ventanas abiertas del proceso.
        val windowFocusListener = ViewTreeObserver.OnWindowFocusChangeListener { _ ->
            val activo = TecladoPrefs.bloquearTecladoFlow.value
            sincronizarTodasLasVentanas(view, context, activo)
            if (activo) {
                view.post { sincronizarTodasLasVentanas(view, context, true) }
            }
        }

        observer.addOnGlobalLayoutListener(layoutListener)
        observer.addOnGlobalFocusChangeListener(focusListener)
        observer.addOnWindowFocusChangeListener(windowFocusListener)

        onDispose {
            if (observer.isAlive) {
                observer.removeOnGlobalLayoutListener(layoutListener)
                observer.removeOnGlobalFocusChangeListener(focusListener)
                observer.removeOnWindowFocusChangeListener(windowFocusListener)
            }
        }
    }
}

/**
 * Registro débil de vigías de foco para ventanas de diálogo descubiertas dinámicamente,
 * evitando duplicar listeners o retener vistas cerradas en memoria.
 */
private val vigiasDialogosRegistrados =
    WeakHashMap<View, ViewTreeObserver.OnGlobalFocusChangeListener>()

/**
 * Aplica o libera el bloqueo del teclado táctil en la ventana actual y en todas las ventanas
 * de diálogos/modales abiertas en el proceso (R25: Padre a Hijos sin excepciones).
 */
private fun sincronizarTodasLasVentanas(
    viewReferencia: View,
    context: Context,
    bloquear: Boolean
) {
    val ventanaActivity = context.obtenerActivity()?.window
    val ventanaLocal = viewReferencia.obtenerVentana() ?: ventanaActivity

    if (ventanaLocal != null) {
        aplicarEstadoEnVentana(ventanaLocal, viewReferencia, context, bloquear)
    }

    if (ventanaActivity != null && ventanaActivity !== ventanaLocal) {
        aplicarEstadoEnVentana(ventanaActivity, ventanaActivity.decorView, context, bloquear)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val vistasRaiz = runCatching { WindowInspector.getGlobalWindowViews() }.getOrDefault(emptyList())
        for (raiz in vistasRaiz) {
            if (!raiz.isAttachedToWindow) continue
            val ventanaRaiz = raiz.buscarDialogWindowProvider()?.window
                ?: if (raiz === ventanaActivity?.decorView) ventanaActivity else null

            if (ventanaRaiz != null) {
                aplicarEstadoEnVentana(ventanaRaiz, raiz, context, bloquear)
            } else {
                aplicarEstadoEnVistaRaizSinWindow(raiz, context, bloquear)
            }
            asegurarVigiaFocoEnRaiz(raiz, ventanaRaiz, context)
        }
    }
}

private fun asegurarVigiaFocoEnRaiz(raiz: View, ventana: Window?, context: Context) {
    if (vigiasDialogosRegistrados.containsKey(raiz)) return
    val obs = raiz.viewTreeObserver
    if (!obs.isAlive) return

    val listener = ViewTreeObserver.OnGlobalFocusChangeListener { _, _ ->
        if (TecladoPrefs.bloquearTecladoFlow.value) {
            raiz.post {
                if (ventana != null) {
                    ocultarTeclado(ventana, raiz, context)
                } else {
                    aplicarEstadoEnVistaRaizSinWindow(raiz, context, true)
                }
            }
        }
    }
    obs.addOnGlobalFocusChangeListener(listener)
    vigiasDialogosRegistrados[raiz] = listener
}

private fun aplicarEstadoEnVentana(
    ventana: Window,
    view: View,
    context: Context,
    @Suppress("UNUSED_PARAMETER") bloquear: Boolean
) {
    ventana.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
    ventana.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    )
    ocultarTeclado(ventana, view, context)
}

private fun aplicarEstadoEnVistaRaizSinWindow(
    raiz: View,
    context: Context,
    @Suppress("UNUSED_PARAMETER") bloquear: Boolean
) {
    val params = raiz.layoutParams as? WindowManager.LayoutParams
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    if (params != null && wm != null && raiz.isAttachedToWindow) {
        val teniaFlag = (params.flags and WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM) != 0
        if (!teniaFlag) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            runCatching { wm.updateViewLayout(raiz, params) }
        }
    }
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(raiz.windowToken, 0)
}

private fun ocultarTeclado(ventana: Window, view: View, context: Context) {
    ventana.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(view.windowToken, 0)
    WindowCompat.getInsetsController(ventana, view).hide(WindowInsetsCompat.Type.ime())
}

private fun View.buscarDialogWindowProvider(): DialogWindowProvider? {
    if (this is DialogWindowProvider) return this
    if (this is ViewGroup) {
        for (i in 0 until childCount) {
            val encontrado = getChildAt(i)?.buscarDialogWindowProvider()
            if (encontrado != null) return encontrado
        }
    }
    return null
}

private tailrec fun View.obtenerVentana(): Window? {
    if (this is DialogWindowProvider) return window
    val padre = parent
    if (padre is View) return padre.obtenerVentana()
    return context.obtenerActivity()?.window
}

private tailrec fun Context.obtenerActivity(): Activity? {
    if (this is Activity) return this
    if (this is ContextWrapper) return baseContext.obtenerActivity()
    return null
}

