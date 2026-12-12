---
name: 09-blindaje-concurrencia
description: Autoridad técnica para concurrencia en Kotlin/Firestore: idempotencia por operationId, transacciones puras (sin side-effects), optimistic locking por versión, control de carreras entre terminales, doble toque y protocolo de resolución de conflictos.
---

# 09 — Blindaje contra Concurrencia (2026)

## Regla madre
La pantalla, un botón deshabilitado o una lectura previa son solo una fotografía vieja. Toda decisión crítica se toma contra el estado actual del servidor dentro de una transacción atómica, con identidad única (`operationId`) y verificación de versión o estado.

---

## 1. Estímulos y Frenos Automáticos
Si al escribir o revisar código detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Generas el `operationId` (`UUID.randomUUID()`) dentro del `onClick`, dentro del reintento o dentro de `runTransaction` | **STOP.** Si hay timeout y la persona reintenta, generará un ID nuevo y duplicará el cobro o stock. El `operationId` nace con la intención/borrador y se reutiliza en todos los reintentos hasta confirmarse. |
| Hay efectos secundarios dentro de `runTransaction { ... }` (mutar `StateFlow`, lanzar corrutinas, emitir toasts, generar IDs aleatorios) | **EXTRAE.** Firestore reintenta el bloque de la transacción automáticamente hasta 5 veces ante contención; el bloque debe ser 100% puro y determinístico. |
| Usas `delay(500)`, `debounce` o solo `enabled = !isLoading` en Compose como única protección contra doble envío | **BLINDA EN 2 CAPAS.** En ViewModel usa guardia atómica (`Mutex` o `Job?.isActive`) y en servidor usa `operationId` + `runTransaction`. |
| Haces `doc.get()` fuera de la transacción, validas en Kotlin y luego haces `doc.update()` | **UNIFICA.** Esa ventana permite carreras entre dos terminales. Lectura, validación de transición/versión y escritura van dentro del mismo `runTransaction`. |
| Sobrescribes un documento completo o un estado sin comprobar `version` ni el estado previo en el servidor | **EXIGE PRECONDICIÓN.** Verifica `estadoActual` y/o `version == versionEsperada` dentro de la transacción y sube `version + 1` al guardar. |
| Ante un conflicto devuelves un error genérico, una lista vacía o simulas éxito | **APLICA PROTOCOLO DE CONFLICTO.** Rechaza la acción incompatible, devuelve el estado real del servidor y explica qué cambió sin inventar quién lo hizo. |

---

## 2. Los 4 Pilares Técnicos del Blindaje

### A. Idempotencia real (operationId)
Toda mutación que pueda duplicar dinero, stock, comprobantes o movimientos debe llevar un `operationId` único:

- **Cuándo nace:** Al abrir/iniciar el intento de operación (en el ViewModel o borrador), nunca al reintentar.
- **Cómo se verifica en servidor:** Usar `operationId` como ID determinístico del documento creado (ej. `ventas/{operationId}` o `operaciones/{operationId}`) y comprobar `if (tx.get(opRef).exists()) return Resultado.YaProcesado` dentro del mismo `runTransaction`.
- **Cuándo se renueva:** Solo cuando la operación se confirma con éxito o el usuario inicia una operación nueva distinta.
- **Timeout con duda:** Si el servidor terminó pero la red cayó antes de responder, el reintento envía el mismo `operationId`, el servidor reconoce que ya existe y devuelve el resultado real sin duplicar.

### B. Optimistic Locking (version) y Transiciones Válidas
Para documentos compartidos que varias terminales pueden editar o cambiar de estado (ej. caja, pedido, stock, lote):

- **Control de versión:** Mantener un campo `version: Long` en el documento. Dentro de `runTransaction`, comparar `versionServidor == versionEsperada`. Si difieren, abortar con `ConflictoConcurrencia`. Si coinciden, escribir con `version = versionServidor + 1`.
- **Máquina de estados:** Validar siempre la transición en el servidor (ej. solo pasa a `CERRADA` si hoy está `ABIERTA`; prohibido anular algo ya `ANULADO`).
- **Escritura parcial:** Modificar únicamente los campos propios de la operación; nunca pisar campos ajenos con una copia vieja.

### C. Transacciones Puras en Firestore
- **Orden estricto:** 100% de los `tx.get(...)` antes del primer `tx.set(...)` / `tx.update(...)`.
- **Cero side-effects:** Todo log, notificación de UI, cierre de formulario o refresco ocurre después de que `runTransaction(...).await()` retorne con éxito.
- **No sustituir por esperas:** Prohibido usar `delay(...)` para "dar tiempo a que termine otra terminal".

### D. Guardia Local en ViewModel (Anti doble toque)
El botón deshabilitado mejora la UX, pero en código el ViewModel debe garantizar exclusión mutua por acción:

- Usar un `Mutex` (`if (!mutex.tryLock()) return`) o verificar si el `Job` activo de esa operación sigue corriendo antes de lanzar otro envío.
- Liberar el `Mutex` siempre en un bloque `finally`.

---

## 3. Protocolo Obligatorio ante un Conflicto
Cuando dos terminales compiten y una pierde la carrera:

- Rechazar la escritura incompatible (sin tocar BD).
- Leer y devolver el estado real y vigente del servidor (o dejar que el listener activo lo refleje).
- Actualizar en UI únicamente lo que cambió.
- Informar con honestidad qué ocurrió en lenguaje de negocio, sin inventar quién lo hizo (ej. "Esta caja ya fue cerrada" en lugar de "Juan cerró la caja" si no consta en el documento).
- Permitir continuar solo si es válido: Si el nuevo estado invalidó la acción (ej. stock agotado o documento ya anulado), bloquear el reintento y guiar al siguiente paso.

---

## 4. Molde Canónico en Kotlin + Firestore

```kotlin
sealed interface ResultadoMutacion<out T> {
    data class Exito<T>(val dato: T, val yaExistia: Boolean = false) : ResultadoMutacion<T>
    data class Conflicto(val mensajeNegocio: String, val estadoActualServidor: String) : ResultadoMutacion<Nothing>
}

class OrdenRepositorioConcurrencia(
    private val firestore: FirebaseFirestore
) {
    /**
     * Aprueba una orden garantizando idempotencia (operationId) y control de versión.
     * La lectura, validación y escritura ocurren atómicamente en un solo runTransaction puro.
     */
    suspend fun aprobarOrden(
        negocioId: String,
        sedeId: String,
        ordenId: String,
        operationId: String, // Nacido en el ViewModel al iniciar el intento; estable en reintentos
        versionEsperada: Long
    ): ResultadoMutacion<Long> {
        val baseRef = firestore.collection("negocios").document(negocioId)
            .collection("sedes").document(sedeId)
        val ordenRef = baseRef.collection("ordenes").document(ordenId)
        val huellaRef = baseRef.collection("operaciones_procesadas").document(operationId)

        return firestore.runTransaction { tx ->
            // 1. TODAS LAS LECTURAS PRIMERO (sin side-effects)
            val huellaSnap = tx.get(huellaRef)
            val ordenSnap = tx.get(ordenRef)

            // 2. IDEMPOTENCIA: si el servidor ya procesó este operationId (ej. timeout + reintento)
            if (huellaSnap.exists()) {
                val versionActual = ordenSnap.getLong("version") ?: versionEsperada
                return@runTransaction ResultadoMutacion.Exito(
                    dato = versionActual,
                    yaExistia = true
                )
            }

            if (!ordenSnap.exists()) {
                return@runTransaction ResultadoMutacion.Conflicto(
                    mensajeNegocio = "La orden ya no existe en el servidor.",
                    estadoActualServidor = "ELIMINADA"
                )
            }

            // 3. PRECONDICIÓN DE ESTADO Y VERSIÓN (Optimistic Locking)
            val estadoServidor = ordenSnap.getString("estado").orEmpty()
            val versionServidor = ordenSnap.getLong("version") ?: 0L

            if (estadoServidor != "PENDIENTE") {
                return@runTransaction ResultadoMutacion.Conflicto(
                    mensajeNegocio = "La orden ya cambió a estado $estadoServidor en otra terminal.",
                    estadoActualServidor = estadoServidor
                )
            }
            if (versionServidor != versionEsperada) {
                return@runTransaction ResultadoMutacion.Conflicto(
                    mensajeNegocio = "La orden fue modificada mientras la editabas. Revisa los datos actualizados.",
                    estadoActualServidor = estadoServidor
                )
            }

            // 4. TODAS LAS ESCRITURAS AL FINAL (campos parciales + nueva versión + huella)
            val nuevaVersion = versionServidor + 1L
            tx.update(
                ordenRef,
                mapOf(
                    "estado" to "APROBADA",
                    "version" to nuevaVersion,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                huellaRef,
                mapOf(
                    "operationId" to operationId,
                    "recursoId" to ordenId,
                    "procesadoEn" to FieldValue.serverTimestamp()
                )
            )

            ResultadoMutacion.Exito(dato = nuevaVersion, yaExistia = false)
        }.await()
    }
}
```

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Escrituras multirrama (`ParametrosPadre ➔ PaqueteContrato`), límite de 500 ops y protocolo no-atómico ➔ `06-ssot-padre-hijos` (R25).
- Acceso a Firestore, contexto `negocioId`/`sedeId` (R1), caché offline y taxonomía de errores R28 ➔ `08-firebase-android`.
- Comportamiento visual tras guardar (cierre de formulario, botón cargando, botón Atrás) ➔ `10-estado-post-mutacion`.
- Creación de roles, permisos o reglas nuevas de negocio/seguridad ➔ prohibido aquí; consultar al dueño (`05-reglas-negocio-producto` · R16).

---

## 6. Gate de Auditoría Pre-Entrega (Las 7 Respuestas Obligatorias)
Una operación compartida o crítica NO está terminada si el código no responde con evidencia verificable a estos 7 escenarios:

- [ ] **Doble toque / doble envío:** Guardia de `Mutex`/`Job` en ViewModel + verificación por `operationId` en servidor.
- [ ] **Pantalla vieja:** Precondición de `version` o estado verificada dentro de `runTransaction`.
- [ ] **Otra terminal actuó primero:** La transición incompatible se rechaza sin pisar datos nuevos.
- [ ] **Timeout tras éxito en servidor:** El reintento reutiliza el mismo `operationId`, detecta la huella y devuelve `yaExistia = true` sin duplicar.
- [ ] **Fuente de verdad:** La decisión final la toma el estado leído dentro de la transacción en el servidor, nunca la UI ni una lectura previa suelta.
- [ ] **Experiencia del perdedor:** Quien pierde la carrera ve la causa real (sin inventar culpable) y no un error vacío ni un falso éxito.
- [ ] **Estado posterior:** Solo se actualiza lo cambiado y se permite continuar únicamente si el estado real del servidor lo habilita.
