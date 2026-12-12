---
name: 08-firebase-android
description: Contrato técnico 2026 para Cloud Firestore en Android (Kotlin + Coroutines + KTX): aislamiento multi-sede, control de caché offline (Source.SERVER y SnapshotMetadata), consultas eficientes con Aggregate Queries, escritura segura y taxonomía estricta de errores R28.
---

# 08 — Firebase Android: Datos Correctos y Vigentes (2026)

## Regla madre
Firebase nunca se usa "a ciegas": ninguna falla queda oculta, ningún dato se mezcla entre farmacias o sedes, el caché offline jamás se confunde con confirmación real del servidor y la pantalla solo muestra verdad verificada.

---

## 1. Estímulos y Frenos Automáticos
Si al escribir o revisar código en `datos/` detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| `negocioId` o `sedeId` viene como parámetro libre de la UI en vez de la sesión oficial | **STOP (R1/R7).** Obtén el contexto exclusivamente desde el proveedor oficial de sesión y valida pertenencia antes de leer/escribir. |
| Usas `doc.get().await()` (caché por defecto) para validar dinero, stock, caja o permisos | **USA `Source.SERVER` o `runTransaction`.** El caché offline puede devolver estado vencido sin avisar. |
| Un `addSnapshotListener` manual se registra sin limpieza o sin cancelar al cambiar de sede | **MIGRA A KTX.** Usa `query.snapshots(MetadataChanges.INCLUDE)` encadenado con `flatMapLatest` sobre el flujo de sesión/sede. |
| Descargas una colección completa para contar elementos, sumar montos o filtrar en memoria | **OPTIMIZA.** Filtra con `.whereEqualTo(...)` en Firestore, pagina con `.limit(N) + startAfter`, o usa Aggregate Queries (`count()`, `sum()`). |
| Intentas usar `.select(...)` en el SDK de Android | **PROHIBIDO.** No existe en el SDK cliente de Android; usa documentos de resumen o subcolecciones diseñadas para lectura. |
| Colocas `FieldValue.serverTimestamp()` dentro de una lista o `FieldValue.arrayUnion(...)` | **PROHIBIDO.** Firestore lo rechaza; úsalo solo en campos de primer nivel o submapas directos. En listas usa `Timestamp.now()` válido. |
| Un `catch (e: Exception)` captura todo y devuelve `emptyList()`, `0` o `Result.failure("Error, intenta de nuevo")` | **CORRIGE (R28).** Relanza siempre `CancellationException`, loguea la excepción íntegra y mapea el código exacto de Firestore. |
| Guardas precios, totales o costos como `Double` o `Float` | **INACEPTABLE.** Usa `Long` (céntimos) o `String` exacto desde `BigDecimal` para evitar errores de punto flotante. |

---

## 2. Contexto Multi-Tenant y Ciclo de Vida Reactivo (R1 · R7)
- **Fuente única de contexto:** `negocioId` y `sedeId` salen siempre de la sesión oficial autorizada, nunca de argumentos editables de pantalla.
- **Verificación obligatoria:** Toda lectura y escritura valida que el documento pertenezca al `negocioId` (y `sedeId`, si aplica) activo. Si el contexto es nulo o no coincide, se aborta de inmediato con causa clara.
- **Cancelación automática al cambiar contexto:** Toda observación en vivo se cuelga del flujo de sesión mediante `flatMapLatest`. Al cambiar de farmacia, sucursal o cuenta, los listeners anteriores se cancelan automáticamente y sus respuestas tardías se descartan.
- **Reglas del servidor:** Tanto el código cliente como las Security Rules deben bloquear acceso cruzado. Prohibido modificar reglas o permisos sin aprobación expresa del dueño (R16).

---

## 3. Estrategia de Lectura, Caché Offline y Eficiencia

### A. Elección del tipo de lectura
- **Escucha en vivo (`snapshots()`):** Cuando otro usuario o terminal puede cambiar el dato mientras la persona decide (ej. caja activa, stock en POS, órdenes en curso).
- **Lectura puntual (`get(Source.SERVER)`):** Para datos críticos antes de decidir o acciones puntuales que exigen frescura garantizada.
- **Lectura estándar (`get()`):** Solo para catálogos poco volátiles o vistas que toleran recarga manual explícita.

### B. Control de Caché Offline (Regla crítica Android)
Firestore Android habilita caché local por defecto; por eso toda lectura crítica debe inspeccionar `snapshot.metadata`:

- `metadata.isFromCache`: Si es `true` en una operación de dinero, stock o cierre, no tratar como verdad confirmada del servidor; mostrar indicador claro de datos sin sincronizar o exigir `Source.SERVER`.
- `metadata.hasPendingWrites`: Indica que el cambio solo existe en el dispositivo y aún no lo confirmó el servidor. Nunca anunciar "Guardado exitoso" hasta que la tarea/transacción confirme en el servidor.

### C. Costo y Escalabilidad
- **Filtrar en servidor:** Nunca bajar toda una colección para descartar filas en la app.
- **Paginación real:** Listas grandes (historial, kardex, ventas) usan obligatoriamente `.orderBy(...) + .limit(N) + .startAfter(ultimoDoc)`, indicando en pantalla si existen más resultados.
- **Aggregate Queries (2026):** Para contadores, totales o promedios de colecciones usar `query.count().get(AggregateSource.SERVER)` o `query.aggregate(AggregateField.sum("campo"))` en lugar de descargar documentos.

---

## 4. Reglas Duras de Escritura en Firestore
- **Validar y escribir dentro de la misma transacción:** Nunca hacer `get()` seguido de `update()` por separado para stock, saldos o estados críticos. Usar `runTransaction` (todas las lecturas antes que cualquier escritura).
- **Actualización parcial:** Modificar únicamente los campos que cambiaron (`update(mapOf(...))` o `SetOptions.mergeFields(...)`). El resto del documento se conserva intacto.
- **Marca atómica de actividad (R13):** Toda operación que agregue, reduzca, mueva o ajuste stock o lotes debe marcar la actividad del producto mediante `ActividadProductoHelper` dentro de la misma transacción atómica. Ningún flujo de inventario puede omitirla.
- **Timestamps y tipos:**
  - `FieldValue.serverTimestamp()` solo en campos raíz o submapas directos; nunca dentro de arrays ni `arrayUnion()`.
  - Fechas consultables u ordenables en `com.google.firebase.Timestamp`, nunca strings formateados.
  - Dinero en `Long` (céntimos) o `String` decimal exacto; prohibido `Double`/`Float`.
- **Cero datos falsos:** Prohibido inyectar datos de prueba, relleno o estados decorativos en el Firestore real de la aplicación.

---

## 5. Verdad de Datos y Taxonomía de Errores (R28)

### Reglas de honestidad
- **Un error nunca se disfraza:** Prohibido devolver lista vacía, `0`, estado simulado o éxito cuando Firestore falla.
- **4 estados visibles obligatorios:** La pantalla distingue explícitamente entre: Cargando, Vacío real, Error real y Actualizando con datos previos.
- **Consultas múltiples coordinadas:** Si un flujo ejecuta varias consultas en paralelo, comparten un único manejo de error; ninguna falla en silencio.
- **Logs completos, mensaje humano:** Registrar la excepción completa en logs técnicos; mostrar a la persona un mensaje de negocio fiel a la causa real con siguiente paso concreto, sin trazas crudas.
- **Coroutines seguras:** En todo `try/catch`, si `e is CancellationException`, relanzarla siempre (`throw e`).

### Clasificación estricta R28 (FirebaseFirestoreException.Code)
Solo 3 causas son errores operativos aceptables (con botón de acción / reintento):

| Causa operativa (R28) | Códigos Firestore / Auth | Salida obligatoria en pantalla |
| :--- | :--- | :--- |
| 1. Sin conexión | `UNAVAILABLE`, `DEADLINE_EXCEEDED` | "Sin conexión con el servidor. Revisa tu internet y reintenta." (Conserva lo escrito). |
| 2. Sesión inválida | `UNAUTHENTICATED` / token revocado | "Tu sesión venció. Inicia sesión nuevamente." (Conserva borrador seguro). |
| 3. Permiso denegado | `PERMISSION_DENIED` (cuando el rol realmente no tiene acceso) | "No tienes permiso para esta acción. Solicita acceso al administrador." |

Todo lo demás es un **DEFECTO** de código o configuración (prohibido taparlo con "Ocurrió un error, intenta de nuevo"):

- `FAILED_PRECONDITION` ➔ Índice compuesto faltante o precondición rota: crear índice o corregir consulta.
- `INVALID_ARGUMENT` / deserialización null ➔ Corregir validación previa o modelo.
- `NOT_FOUND` / `ALREADY_EXISTS` / `ABORTED` ➔ Resolver con transacción, idempotencia o reconciliación (y si otra terminal invalidó el dato, informar el estado real).
- `PERMISSION_DENIED` cuando el usuario sí debería tener permiso ➔ Defecto en Security Rules o contexto mal enviado; se corrige de raíz.

---

## 6. Molde Canónico Kotlin / Firestore (2026)

```kotlin
class VentasFirestoreDataSource(
    private val firestore: FirebaseFirestore,
    private val sesionFlow: StateFlow<ContextoSesion?>
) {
    // 1. Escucha reactiva ligada al ciclo de vida del contexto (cancela y descarta al cambiar sede)
    fun observarVentasActivas(limite: Long = 50L): Flow<EstadoLectura<List<VentaDto>>> =
        sesionFlow.flatMapLatest { sesion ->
            if (sesion == null) {
                return@flatMapLatest flowOf(EstadoLectura.ErrorOperativo.SesionInvalida)
            }
            firestore.collection("negocios").document(sesion.negocioId)
                .collection("sedes").document(sesion.sedeId)
                .collection("ventas")
                .orderBy("creadoEn", Query.Direction.DESCENDING)
                .limit(limite)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.toObjects(VentaDto::class.java)
                    EstadoLectura.Exito(
                        datos = items,
                        desdeCache = snapshot.metadata.isFromCache,
                        pendienteSincronizar = snapshot.metadata.hasPendingWrites
                    )
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(mapearErrorFirestoreR28(e))
                }
        }

    // 2. Aggregate Query 2026: contar en servidor sin descargar documentos
    suspend fun contarVentasDelDia(negocioId: String, sedeId: String, inicioDia: Timestamp): Long {
        val snapshot = firestore.collection("negocios").document(negocioId)
            .collection("sedes").document(sedeId)
            .collection("ventas")
            .whereGreaterThanOrEqualTo("creadoEn", inicioDia)
            .count()
            .get(AggregateSource.SERVER)
            .await()
        return snapshot.count
    }

    // 3. Mapeo estricto R28: separa las 3 causas operativas de los defectos de raíz
    private fun mapearErrorFirestoreR28(error: Throwable): EstadoLectura.Error {
        Log.e("VentasFirestore", "Fallo Firestore", error)
        val code = (error as? FirebaseFirestoreException)?.code
        return when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                EstadoLectura.ErrorOperativo.SinConexion
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                EstadoLectura.ErrorOperativo.SesionInvalida
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                EstadoLectura.ErrorOperativo.PermisoDenegado
            else ->
                // Defecto técnico (ej. FAILED_PRECONDITION, INVALID_ARGUMENT): nunca disfrazar de "reintentar"
                EstadoLectura.DefectoTecnico(codigo = code?.name ?: "DESCONOCIDO", causa = error)
        }
    }
}
```

---

## 7. Delegación Estricta (Cero Duplicación)
- Escrituras multirrama (`ParametrosPadre ➔ PaqueteContrato`), límite de 500 ops y estrategia no-atómica ➔ `06-ssot-padre-hijos` (R25).
- Doble toque, carreras entre terminales, idempotencia y reintentos ➔ `09-blindaje-concurrencia`.
- Cierre de formulario, botón bloqueado, navegación Atrás y refresco post-guardado ➔ `10-estado-post-mutacion`.
- Separación `ui/` vs `datos/` (cero imports de Firebase en Compose) ➔ `03-arquitectura-limpia` (R5).

---

## 8. Gate de Auditoría Pre-Entrega
Antes de dar por terminada cualquier integración con Firebase, verificar con evidencia real:

- [ ] **Aislamiento (R1/R7):** Toda lectura/escritura usa `negocioId` y `sedeId` de la sesión oficial y cancela listeners al cambiar contexto (`flatMapLatest`).
- [ ] **Vigencia real:** Operaciones de dinero/stock usan `runTransaction` o `Source.SERVER`; nunca se confunde `isFromCache`/`hasPendingWrites` con confirmación del servidor.
- [ ] **Eficiencia:** Consultas filtradas en servidor, paginadas con `limit + startAfter`, y conteos/sumas con Aggregate Queries (sin descargar colecciones enteras).
- [ ] **Escritura limpia:** Actualizaciones parciales, `serverTimestamp()` fuera de arrays, dinero sin `Double` y marca atómica con `ActividadProductoHelper` en todo flujo de inventario.
- [ ] **R28 estricto:** `CancellationException` nunca silenciada; solo conexión, sesión o permiso llegan como error operativo reintentable; cualquier otro código se corrige en la raíz.
- [ ] **Honestidad visual:** Ningún error se convierte en lista vacía, cero ni éxito simulado.
