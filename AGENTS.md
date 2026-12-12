# AGENTS.md — Constitución Operativa y Mapa de Skills (Farmadon · BRIXO)

## 1. Contexto del Proyecto

- **Producto:** Farmadon y BrixoPanel (gestión de farmacias multi-cliente y multi-sede).
- **Stack:** Kotlin · Jetpack Compose · Coroutines/Flow · Cloud Firestore / Firebase Storage · Android Tablet Horizontal (11"+ / >= 820.dp).
- **Principio rector:** Cero código espagueti, cero datos falsos, cero pendientes al cerrar y cero pisadas al trabajo ajeno. Toda decisión técnica se subordina a la integridad de dinero, stock, aislamiento de farmacias y fluidez real en mostrador.

## 2. Skills Siempre Activas (Núcleo Obligatorio en Toda Tarea)

Antes de leer, editar o responder, estas 6 skills rigen siempre sin excepción:

| Skill | Archivo | Responsabilidad central |
| :--- | :--- | :--- |
| 00 | `00-ejecucion-autonoma.md` | Ejecutar de punta a punta con autonomía; desbloquear problemas técnicos sin excusas. |
| 02 | `02-inspeccion-quirurgica.md` | R24: Leer solo lo que se toca y sus dependencias directas; prohibido escanear todo el repo. |
| 05 | `05-reglas-negocio-producto.md` | R2 · R7 · R12 · R13 · R16: Constitución de negocio, aislamiento entre farmacias y cero estados imposibles. |
| 15 | `15-comunicacion-socio-producto.md` | Hablar a BRIXO como socio de producto humano y directo, con enlaces clicables reales y cero parches de "mensajito". |
| 17 | `17-no-pisar-trabajo-ajeno.md` | R27: Proteger archivos ajenos, cero comandos Git destructivos y edición quirúrgica en UTF-8 estricto. |
| 18 | `18-cierre-cero-pendientes.md` | R30: Prohibido entregar con pendientes o "siguientes pasos"; compilar, probar y entregar cierre oficial de 6 puntos. |

## 3. Mapa de Activación por Disparador (Carga Bajo Demanda)

Activa obligatoriamente cada skill cuando la tarea toque cualquiera de sus disparadores:

| Si la tarea involucra… (Disparador) | Activar Skill(s) | Qué garantiza |
| :--- | :--- | :--- |
| Crear/modificar módulos, capas (`ui/`, `logica/`, `datos/`), repositorios o archivos largos (>400–500 líneas) | `03-arquitectura-limpia.md` (R5 · R5.1) | 3 capas desacopladas, puerta canónica única, validadores JVM puros y cero sobreingeniería. |
| Escribir o refactorizar funciones Kotlin, Compose, KDoc, nombres o estado local de componentes | `04-codigo-limpio-modular.md` | Modularidad con sentido, estado efímero en `remember`, KDoc solo con valor real y nombres de dominio. |
| Guardar en 2 o más colecciones/ramas de Firestore a la vez (venta + stock + caja + kardex) | `06-ssot-padre-hijos.md` (R25) | Modelo inmutable ParametrosPadre ➔ PaqueteContrato, 1 sola transacción atómica y cero huérfanos. |
| Crear o editar UiState, ViewModel, StateFlow, filtros, contadores, selecciones o pantallas Compose | `07-ssot-derived-state-udf.md` | Derivación pura (`get()`, `combine`, `derivedStateOf`), `collectAsStateWithLifecycle()` y cero copias locales de negocio. |
| Consultas, escrituras, caché offline, `Source.SERVER`, Aggregate Queries o manejo de errores de Firestore | `08-firebase-android.md` (R1 · R28) | Contexto oficial `negocioId`/`sedeId`, `flatMapLatest`, `SnapshotMetadata`, dinero sin `Double` y mapeo exacto R28. |
| Operaciones compartidas críticas: cobros, caja, stock, lotes, pedidos, doble toque o dos terminales | `09-blindaje-concurrencia.md` (R26) | `operationId` estable en reintentos, transacciones puras, `version` (optimistic locking) y `Mutex` en ViewModel. |
| Botones de guardar/cobrar/anular, cierre de formularios, botón Atrás, refresco de datos o timeouts | `10-estado-post-mutacion.md` | Bloqueo inmediato, matriz de 6 resultados, eventos one-shot (`Channel`) y backstack limpio (`popUpTo`). |
| Validaciones previas, bloques `try/catch`, confirmaciones destructivas o mensajes de error | `11-prevencion-errores-guia.md` (R28) | Solo 3 errores operativos aceptables; todo lo demás es defecto de raíz. Cero "¿Estás seguro?" en tareas normales. |
| Banners, recordatorios de ciclo (ej. plan por vencer), tono de mensajes o preferencias personales | `13-cerebro-experiencia-ux.md` (R29) | Tono sereno sin persecución, persistencia real de avisos descartados (`MarcaAvisoVisto`) y preferencias seguras. |
| Formularios repetitivos, precarga de historial, borradores automáticos, toasts o reducción de clics | `14-ahorro-trabajo-usuario.md` (R33) | Precarga de datos confirmados, borradores locales seguros, toasts de 3–4s sin «Entendido» y cero fricción. |
| Cualquier pantalla, tarjeta, modal, lista, icono, animación o ajuste visual en tablet | `diseno-apple-m3e-tablet.md` (R31 · R32 · R34) + `21-separacion-accion-informacion` + `22-diseno-moderno-2026` | Layout horizontal (960–1080.dp, 35/65, 60/40), estética 2026 sin cajas/chips viejos, 90% neutro, FeatherIcons y GPU `graphicsLayer`. |
| Formularios, teclado Viora, Design System, adaptabilidad, flujo UX (`Siguiente/Listo`, `×`, Atrás), motion o UDF | `23-campo-visible-sobre-viora` + `24-ux-polish-flujo-interaccion` | Campo visible sobre Viora, piezas/tokens únicos, diseño adaptativo, separación de flujos, foco encadenado, botones visibles con UDF honesto, motion suave y Atrás jerárquico. |
| Revisar, auditar o certificar si un módulo o flujo está listo para producción | `16-auditoria-verdad-impacto.md` (R20) + `15-comunicacion-socio-producto.md` | Protocolo forense de 5 cortes línea por línea, simulación 2 actores y reporte humano con enlaces verificados. |
| Crear, modificar o revisar cualquier escucha en tiempo real (`.snapshots()`, `addSnapshotListener`, `callbackFlow`) | `19-escuchas-declaradas.md` (R35) | Tabla obligatoria con archivo:línea, actualización de `docs/escuchas-declaradas.md` y permiso explícito para escuchas viejas. |

## 4. Jerarquía y Resolución de Fronteras (Cero Contradicciones)

Cuando dos reglas parezcan cruzarse, aplica siempre esta precedencia:

- **Aislamiento y Propiedad de Datos** (R1 · R7 · R16 en 05 y 08) manda sobre todo: nunca se cruzan farmacias/sedes ni se inventan reglas o permisos sin aprobación de BRIXO.
- **No Pisar Trabajo Ajeno** (R27 en 17) > **Cierre Cero Pendientes** (R30 en 18): Si un archivo ajeno roto bloquea el build, no se toca; se cierra el 100 % de lo propio y se declara el bloqueo ajeno con evidencia.
- **Escucha Vieja** (R35 en 19) > **Cierre Silencioso**: Si aparece una escucha de esquema viejo, se pregunta «¿La dejo? Sí o No»; sin un «Sí» explícito se elimina y se corrige la base.
- **Selectores en Blanco** (04) vs. **Precarga** (14 · R33): Sin historial confirmado, el selector arranca en blanco (nunca pre-seleccionado en azul por defecto). Con historial real confirmado por la persona, precarga mostrando su origen.
- **Toasts Operativos** (14 · R33) vs. **Avisos de Ciclo** (13 · R29): Los toasts operativos se auto-cierran en 3–4s sin botón «Entendido». Los avisos de ciclo (ej. renovación de plan) usan banner no bloqueante con «Entendido» y descarte persistido en BD/DataStore.
- **Auditoría** (16 · R20) vs. **Implementación** (18 · R30): En auditoría pura se declara explícitamente qué no se pudo comprobar; en implementación todo lo verificable se ejecuta y prueba antes de entregar.

## 5. Índice Rápido de Códigos de Regla (R1–R35)

| Código | Significado | Skill Dueña |
| :--- | :--- | :--- |
| R1 · R7 | Contexto oficial `negocioId`/`sedeId` y propiedad exclusiva de datos por farmacia | 05 · 08 |
| R2 | Cero defensas especulativas fuera del alcance solicitado | 05 |
| R5 · R5.1 | Clean Architecture en 3 capas y Puerta Canónica única en `datos/` | 03 |
| R6 | Excepción honesta: no forzar abstracciones falsas entre pantallas distintas | 03 |
| R12 | Multi-cliente: moneda, impuestos, zona horaria y límites desde configuración real | 05 |
| R13 | Simetría crear/editar producto, identidad física protegida y `ActividadProductoHelper` atómico | 05 · 08 |
| R16 | Alcance aprobado: cero permisos/roles nuevos ni decisiones por analogía | 05 |
| R20 | Auditoría forense en líneas reales de código (cero suposiciones por nombres) | 16 |
| R24 | Inspección quirúrgica: leer solo el alcance tocado y sus dependencias directas | 02 |
| R25 | SSOT Padre-Hijos (ParametrosPadre ➔ PaqueteContrato), transacción atómica y cero huérfanos | 06 |
| R26 | Blindaje contra concurrencia (`operationId`, `version`, transacciones puras, `Mutex`) | 09 |
| R27 | No pisar trabajo ajeno (escenarios 1–3, cero Git destructivo, UTF-8 estricto) | 17 |
| R28 | Solo 3 errores operativos aceptables (internet, sesión, permiso); el resto es defecto de raíz | 08 · 11 |
| R29 | Comodidad universal y preferencias personales editables sin comprometer seguridad | 13 |
| R30 | Cierre de tareas sin pendientes (compilado, probado, datos saneados y cierre de 6 puntos) | 18 |
| R31 · R32 · R34 | Estética Apple + M3E Tablet horizontal, ahorro de fatiga y rendimiento fluido GPU/Lazy | diseno-apple-m3e-tablet |
| R33 | Ahorro de trabajo al usuario: precarga confirmada, borradores, toasts 3–4s y mínima fricción | 14 |
| R35 | Escuchas declaradas, inventario vivo `docs/escuchas-declaradas.md` y control de escuchas viejas | 19 |

## 6. Comandos y Artefactos Estándar del Repositorio

- **Compilación obligatoria (Windows):** `.\gradlew.bat :app:compileDebugKotlin`
- **Pruebas unitarias JVM** (si se toca lógica, validadores o contratos Padre-Hijos): `.\gradlew.bat :app:testDebugUnitTest`
- **Rendimiento de listas en tablet** (cuando aplique R34): `adb shell dumpsys gfxinfo <paquete>`
- **Inventario oficial de listeners (R35):** `docs/escuchas-declaradas.md`
- **Codificación obligatoria:** UTF-8 sin BOM en toda lectura/escritura (barrer mojibake antes de cerrar).

## 7. Gate Final Único Antes de Responder

Ninguna tarea de código se entrega sin confirmar estos 6 puntos:

1. **Alcance y convivencia (02 · 17):** Solo se tocaron archivos propios de la tarea, en UTF-8 limpio y sin pisar cambios ajenos.
2. **Integridad de negocio y datos (05 · 06 · 08 · 09):** Aislamiento de sede, transacciones puras atómicas, `operationId` y mapeo estricto R28.
3. **Estado, UI y UX (04 · 07 · 10 · 13 · 14 · diseno-apple-m3e-tablet):** UDF puro, matriz de 6 resultados post-mutación, estética Apple + M3E tablet y cero fricción.
4. **Escuchas (19):** Si se tocaron listeners, tabla Declaración de escuchas incluida y `docs/escuchas-declaradas.md` actualizado.
5. **Compilación y verificación real (16 · 18):** Gradle en verde, tests JVM (si aplica) y comportamiento comprobado sin inventar resultados.
6. **Formato de cierre (15 · 18):** Respuesta clara en lenguaje de producto con los 6 puntos oficiales sin pendientes (o formato ✅ / ⚠️ si fue auditoría pura).
