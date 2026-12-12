---
name: 10-estado-post-mutacion
description: Gobierna el ciclo completo de una acción que cambia datos: bloqueo, confirmación, errores, conflicto, cancelación y estado posterior. Úsala en ventas, cobros, inventario, pagos o cualquier mutación.
---

# 10 — Estado Posterior a la Mutación (2026)

## Regla madre
La pantalla solo anuncia un resultado verificado por el servidor. Una mutación nunca se marca como exitosa, ni limpia el borrador, ni cierra el formulario antes de confirmación real. Todo resultado cae exactamente en una de 6 clasificaciones con reglas innegociables de UI, memoria, navegación y refresco.

---

## 1. Estímulos y Frenos Automáticos
Si al escribir o revisar código detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Cierro el diálogo, navego atrás o limpio el formulario antes de que `await()` del repositorio confirme | **STOP.** Prohibido el éxito optimista en dinero, stock o documentos. Espera la confirmación real del servidor. |
| Uso `navController.navigate(destino)` tras guardar sin sacar el formulario del backstack | **LIMPIA EL BACKSTACK.** Usa `popUpTo(rutaFormulario) { inclusive = true }` para que pulsar Atrás jamás reabra una operación ya consumida. |
| Meto la navegación o el toast de éxito como un `Boolean` suelto en `StateFlow` sin consumirlo | **USA EVENTOS ONE-SHOT.** Emite efectos únicos vía `Channel(Channel.BUFFERED) + receiveAsFlow()` (o evento con ID consumible) para que no se repitan al rotar o recomponer. |
| El usuario cierra o cancela mientras una escritura crítica ya salió hacia Firestore | **NO DIGAS "NO SE APLICÓ".** Una petición en vuelo puede terminar en el servidor; clasifícala como Pendiente / Desconocido y conserva el `operationId` hasta verificar. |
| Un error de negocio o reintentable borra lo que la persona escribió en el formulario | **CONSERVA EL BORRADOR.** Mantén intactos los campos y el `operationId` para corregir o reintentar sin doble trabajo (R33). |
| Tras guardar un ítem se recarga toda la app o todo el módulo completo | **INVALIDA SELECTIVO.** Refresca únicamente la entidad, lista o resumen afectado (o deja que el `snapshots()` activo lo proyecte). |
| Una respuesta tardía de un formulario o sede anterior actualiza la pantalla nueva | **DESCARTA.** Verifica `contextoId`/sesión o cancela el `Job` al cambiar de contexto. |

---

## 2. Matriz Obligatoria de los 6 Resultados Post-Mutación
Toda mutación (guardar, cobrar, anular, recibir, devolver, editar) sigue el ciclo:

1. Bloquear acción ➔ 2. Ejecutar contra servidor ➔ 3. Clasificar resultado ➔ 4. Aplicar fila exacta de esta matriz.

| Clasificación | Botón / Bloqueo | Borrador y operationId | Diálogo / Navegación | Datos y Mensaje en UI |
| :--- | :--- | :--- | :--- | :--- |
| 1. Éxito confirmado | Permanece bloqueado mientras cierra/sale (evita doble toque al salir). | Limpiar estado temporal y descartar `operationId` consumido. | Cerrar diálogo o navegar con `popUpTo(inclusive = true)`. Atrás no reabre el formulario. | Invalidar caché afectado, reflejar verdad nueva y mostrar confirmación real (toast 3–4s). |
| 2. Error reintentable (R28) (solo internet, sesión o permiso) | Liberar bloqueo para permitir reintento consciente. | Conservar texto escrito y mismo `operationId`. | Permanecer en la misma pantalla/paso. | Mostrar causa real + salida concreta (reintentar, re-iniciar sesión o pedir permiso). |
| 3. Conflicto / contexto obsoleto | Bloquear acción incompatible. | Invalidar copia vieja; descartar borrador incompatible. | Cerrar o actualizar el formulario que apuntaba al estado viejo. | Reflejar verdad actual del servidor y explicar qué cambió sin inventar quién lo hizo. |
| 4. Error permanente de negocio (ej. stock insuficiente, campo inválido) | Liberar bloqueo tras corregir (bloquear solo la acción inválida). | Conservar lo escrito para que la persona corrija sin reescribir. | Permanecer en el campo/paso con el error señalado en el lugar. | Motivo concreto en lenguaje de negocio. No es reintentable ni error técnico (R28). |
| 5. Cancelación del usuario (antes de enviar a servidor) | Liberar bloqueo de inmediato. | Conservar o descartar según la intención explícita del diálogo. | Cerrar modal de confirmación o volver al paso previo. | Reconocer como cancelación consciente (ni error ni éxito). Indicar que no se aplicó. |
| 6. Desconocido / Pendiente (timeout, red caída en vuelo) | Mantener bloqueo de envío nuevo; habilitar solo "Verificar / Reintentar". | NO limpiar borrador y conservar el mismo `operationId` (09). | No cerrar como completado; mostrar estado Pendiente de verificación. | Nunca anunciar éxito. Reintento debe enviar la misma identidad o consultar estado real. |

---

## 3. Reglas Técnicas en Kotlin · Compose · Navigation

### A. Bloqueo visible y atómico
- Al disparar la acción, el ViewModel toma el bloqueo atómico (`Mutex`/`Job`) y emite `procesando = true` en el mismo frame.
- El botón muestra el anillo Apple y texto en gerundio (Guardando…, Cobrando…, Anulando…) según `14-ahorro-trabajo-usuario` (R33).

### B. Navegación limpia (Atrás nunca revive una operación consumida)
Al completar una pantalla de flujo (ej. cobro, creación, recepción), la salida siempre remueve la pantalla consumida de la pila:

```kotlin
navController.navigate(Destino.ResumenVenta(ventaId)) {
    popUpTo(Destino.FormularioVenta) { inclusive = true }
    launchSingleTop = true
}
```

Si era un diálogo o bottom sheet, se cierra únicamente al recibir `EfectoPostMutacion.CerrarYConfirmar`.

### C. Mutaciones automáticas (sin pantalla)
Las operaciones en segundo plano (ej. sincronización, cierres programados, workers) no gestionan navegación ni diálogos, pero sí cumplen obligatoriamente:

- Fuente de verdad verificada.
- Resultado clasificable y registrable en logs.
- Idempotencia por `operationId` (`09-blindaje-concurrencia`).
- Manejo honesto de errores R28 sin fallar en silencio.

---

## 4. Molde Canónico en Kotlin / ViewModel

```kotlin
sealed interface EfectoPostMutacion {
    data class ConfirmarYSalir(val mensaje: String, val recursoId: String) : EfectoPostMutacion
    data class MostrarAviso(val mensaje: String) : EfectoPostMutacion
}

sealed interface EstadoEnvio {
    data object Inactivo : EstadoEnvio
    data object Procesando : EstadoEnvio
    data class ErrorReintentable(val mensaje: String, val accion: String) : EstadoEnvio
    data class ErrorNegocio(val campo: String?, val mensaje: String) : EstadoEnvio
    data class Conflicto(val mensaje: String) : EstadoEnvio
    data class PendienteVerificacion(val operationId: String, val mensaje: String) : EstadoEnvio
}

class CobroViewModel(
    private val repositorio: VentasRepositorio
) : ViewModel() {

    private val mutexEnvio = Mutex()

    // Efectos one-shot: nunca se re-disparan por rotación o recomposición
    private val _efectos = Channel<EfectoPostMutacion>(Channel.BUFFERED)
    val efectos = _efectos.receiveAsFlow()

    fun onConfirmarCobro() {
        if (!mutexEnvio.tryLock()) return
        val estadoActual = _uiState.value
        val opId = estadoActual.operationId // Nació con el carrito; estable en reintentos

        viewModelScope.launch {
            _uiState.update { it.copy(estadoEnvio = EstadoEnvio.Procesando) }
            try {
                when (val res = repositorio.registrarVenta(estadoActual.aComando(opId))) {
                    is ResultadoOperacion.ExitoConfirmado -> {
                        // 1. Limpiar borrador y renovar operationId solo tras confirmación real
                        _uiState.update { it.limpiarTrasExito() }
                        _efectos.send(
                            EfectoPostMutacion.ConfirmarYSalir(
                                mensaje = "Venta registrada",
                                recursoId = res.ventaId
                            )
                        )
                    }
                    is ResultadoOperacion.ErrorOperativoR28 -> {
                        // 2. Conserva borrador y mismo operationId
                        _uiState.update {
                            it.copy(estadoEnvio = EstadoEnvio.ErrorReintentable(res.mensaje, res.accion))
                        }
                    }
                    is ResultadoOperacion.ConflictoServidor -> {
                        // 3. Invalida estado obsoleto y refleja verdad actual
                        _uiState.update {
                            it.aplicarEstadoServidor(res.estadoActual)
                                .copy(estadoEnvio = EstadoEnvio.Conflicto(res.mensajeNegocio))
                        }
                    }
                    is ResultadoOperacion.ErrorNegocio -> {
                        // 4. Conserva texto y marca el campo a corregir
                        _uiState.update {
                            it.copy(estadoEnvio = EstadoEnvio.ErrorNegocio(res.campo, res.mensaje))
                        }
                    }
                    is ResultadoOperacion.PendienteTimeout -> {
                        // 6. Nunca limpia ni anuncia éxito; mantiene mismo operationId
                        _uiState.update {
                            it.copy(
                                estadoEnvio = EstadoEnvio.PendienteVerificacion(
                                    operationId = opId,
                                    mensaje = "Sin respuesta del servidor. Verifica o reintenta sin duplicar."
                                )
                            )
                        }
                    }
                }
            } finally {
                mutexEnvio.unlock()
            }
        }
    }
}
```

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Taxonomía y mapeo de códigos de error R28 + cancelación de listeners ➔ `08-firebase-android`.
- Generación de `operationId`, `runTransaction`, `version` y resolución en servidor ➔ `09-blindaje-concurrencia`.
- Proyección de `UiState` sin copias locales ➔ `07-ssot-derived-state-udf`.
- Botón con anillo Apple, toasts de 3–4s y borradores automáticos ➔ `14-ahorro-trabajo-usuario` (R33).

---

## 6. Gate de Auditoría Pre-Entrega
Antes de cerrar cualquier pantalla o flujo con mutaciones, verificar con evidencia real:

- [ ] **Bloqueo inmediato:** La acción bloquea doble envío (`Mutex` + estado `Procesando`) desde el primer frame.
- [ ] **Confirmación real:** El éxito, limpieza de borrador y cierre ocurren solo tras confirmación del servidor.
- [ ] **Backstack limpio:** Pulsar Atrás después de guardar nunca reabre el formulario consumido (`popUpTo(inclusive = true)`).
- [ ] **Eventos one-shot:** Navegación y mensajes usan `Channel`/consumo único y no se repiten al rotar o recomponer.
- [ ] **Matriz completa:** Reintentable (R28) conserva trabajo y `operationId`; Conflicto invalida contexto viejo; Negocio señala el campo; Cancelación no parece error; Timeout/en-vuelo queda Pendiente.
- [ ] **Invalidación selectiva:** Solo se actualizan los datos afectados; respuestas tardías de contextos anteriores se descartan.
- [ ] **Pruebas de borde:** Se verificaron éxito, error reintentable, conflicto y cancelación cuando aplican.
