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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.WeakHashMap

/**
 * Mantiene oculto el teclado del sistema Android en toda la aplicación.
 *
 * Farmadon usa sus propios teclados en las fichas y en el mostrador. Por eso
 * esta es una política fija del producto, no un detector de hardware: no
 * intenta adivinar si hay un teclado físico, una pistola o un mouse. Solo
 * impide que el teclado nativo de Android tape la pantalla o robe el foco.
 *
 * Se aplica a la ventana actual y a las ventanas de diálogos abiertas.
 */
@Composable
fun AplicarBloqueoTecladoVentana() {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view) {
        sincronizarTodasLasVentanas(view, context)

        val ventanaLocal = view.obtenerVentana()
        val decor = ventanaLocal?.decorView ?: view.rootView
        val observer = decor.viewTreeObserver

        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            sincronizarTodasLasVentanas(view, context)
        }

        val focusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, _ ->
            view.post { sincronizarTodasLasVentanas(view, context) }
        }

        val windowFocusListener = ViewTreeObserver.OnWindowFocusChangeListener {
            sincronizarTodasLasVentanas(view, context)
            view.post { sincronizarTodasLasVentanas(view, context) }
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
 * Registro débil de vigías de foco para ventanas de diálogo descubiertas
 * dinámicamente, evitando duplicar listeners o retener vistas cerradas.
 */
private val vigiasDialogosRegistrados =
    WeakHashMap<View, ViewTreeObserver.OnGlobalFocusChangeListener>()

/**
 * Aplica el bloqueo del teclado del sistema en la ventana actual y en todas
 * las ventanas de diálogos/modales abiertas en el proceso.
 */
private fun sincronizarTodasLasVentanas(
    viewReferencia: View,
    context: Context
) {
    val ventanaActivity = context.obtenerActivity()?.window
    val ventanaLocal = viewReferencia.obtenerVentana() ?: ventanaActivity

    if (ventanaLocal != null) {
        aplicarEstadoEnVentana(ventanaLocal, viewReferencia, context)
    }

    if (ventanaActivity != null && ventanaActivity !== ventanaLocal) {
        aplicarEstadoEnVentana(ventanaActivity, ventanaActivity.decorView, context)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val vistasRaiz = runCatching { WindowInspector.getGlobalWindowViews() }.getOrDefault(emptyList())
        for (raiz in vistasRaiz) {
            if (!raiz.isAttachedToWindow) continue
            val ventanaRaiz = raiz.buscarDialogWindowProvider()?.window
                ?: if (raiz === ventanaActivity?.decorView) ventanaActivity else null

            if (ventanaRaiz != null) {
                aplicarEstadoEnVentana(ventanaRaiz, raiz, context)
            } else {
                aplicarEstadoEnVistaRaizSinWindow(raiz, context)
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
        raiz.post {
            if (ventana != null) {
                ocultarTeclado(ventana, raiz, context)
            } else {
                aplicarEstadoEnVistaRaizSinWindow(raiz, context)
            }
        }
    }
    obs.addOnGlobalFocusChangeListener(listener)
    vigiasDialogosRegistrados[raiz] = listener
}

private fun aplicarEstadoEnVentana(
    ventana: Window,
    view: View,
    context: Context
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
    context: Context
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
