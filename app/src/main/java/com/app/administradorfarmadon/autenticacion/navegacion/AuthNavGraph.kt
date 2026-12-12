package com.app.administradorfarmadon.autenticacion.navegacion

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import com.app.administradorfarmadon.autenticacion.expediente.logica.ConsultarExpedienteViewModel
import com.app.administradorfarmadon.autenticacion.expediente.ui.ConsultarExpedienteScreen
import com.app.administradorfarmadon.autenticacion.login.logica.LoginViewModel
import com.app.administradorfarmadon.autenticacion.login.ui.LoginScreen
import com.app.administradorfarmadon.autenticacion.registro.contenedor.logica.RegistroFarmaciaViewModel
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.RegistroFarmaciaScreen

/**
 * Navegación del acceso (login, registro, consulta de expediente). Cada
 * navegación usa `launchSingleTop`: dos toques rápidos no apilan dos pantallas.
 *
 * @param loginViewModel     estado y acciones del login.
 * @param onRegistroExitoso  avisa cuando un registro terminó bien.
 */
@Composable
fun AuthNavGraph(
    loginViewModel: LoginViewModel,
    onRegistroExitoso: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "login",
        enterTransition = {
            slideInHorizontally(AnimacionesM3E.defaultSpatial<IntOffset>()) { it / 6 } +
                fadeIn(AnimacionesM3E.fastEffects())
        },
        exitTransition = {
            fadeOut(AnimacionesM3E.fastEffects())
        },
        popEnterTransition = {
            slideInHorizontally(AnimacionesM3E.defaultSpatial<IntOffset>()) { -it / 6 } +
                fadeIn(AnimacionesM3E.fastEffects())
        },
        popExitTransition = {
            slideOutHorizontally(AnimacionesM3E.fastSpatial<IntOffset>()) { it / 4 } +
                fadeOut(AnimacionesM3E.fastEffects())
        }
    ) {
        composable(
            route = "login?email={email}",
            arguments = listOf(
                navArgument("email") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val emailPrellenado = backStackEntry.arguments?.getString("email")
            LoginScreen(
                viewModel = loginViewModel,
                emailPrellenado = emailPrellenado,
                onNavigateToRegistro = {
                    navController.navigate("registro") { launchSingleTop = true }
                },
                onNavigateToRegistroCorrection = { uid ->
                    navController.navigate("registro?uid=$uid") { launchSingleTop = true }
                },
                onNavigateToExpediente = {
                    navController.navigate("consultar_expediente") { launchSingleTop = true }
                }
            )
        }

        composable(
            route = "registro?uid={uid}",
            arguments = listOf(
                navArgument("uid") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val uid = backStackEntry.arguments?.getString("uid")
            val registroViewModel: RegistroFarmaciaViewModel = viewModel()

            LaunchedEffect(uid) {
                if (uid != null) {
                    registroViewModel.precargarSolicitudCorreccion(uid)
                }
            }

            RegistroFarmaciaScreen(
                viewModel = registroViewModel,
                onBackClick = { navController.popBackStack() },
                onRegistroExitoso = {
                    onRegistroExitoso()
                },
                onNavigateToLogin = { email ->
                    navController.navigate("login?email=${Uri.encode(email.orEmpty())}") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }

        composable("consultar_expediente") {
            val expedienteViewModel: ConsultarExpedienteViewModel = viewModel()
            ConsultarExpedienteScreen(
                viewModel = expedienteViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToCorregir = { uid ->
                    navController.navigate("registro?uid=$uid") { launchSingleTop = true }
                }
            )
        }
    }
}
