# AGENTS.md — Farmadon (Estándar SaaS Profesional)

> ### 🎯 REGLA #1 DE ENFOQUE: LA TAREA ASIGNADA ES LO ÚNICO QUE SE TOCA (R24)
> Toda IA o programador trabaja únicamente sobre lo que se le asignó y sobre lo que eso afecta — nada más. Si ves algo fuera del encargo, se anota como observación y no se toca. El detalle completo (qué revisar y qué está prohibido) vive en la skill dueña.
> → Dueña: `16-inspeccion-quirurgica` (Regla R24).

> ### 🧩 REGLA DE ARQUITECTURA: MODELO PADRE-HIJOS (SSOT) Y CERO HUÉRFANOS (R25)
> Todo dato, botón o acción que impacte a múltiples partes del sistema se gobierna desde **una sola fuente de verdad (Padre a Hijos)**: toda escritura multirrama nace de una Clase Padre de Contratos y viaja en una única transacción atómica; la pantalla dibuja el `UiState` Padre sin copias paralelas.
> → Dueña: `04-ssot-padre-hijos` (Regla R25) · Estado derivado y UDF: `15-ssot-derived-state-udf`.

---

## 1. Qué es Farmadon

Farmadon es el SaaS con el que una farmacia trabaja todo el día: vende en mostrador, controla su inventario y lotes, administra su caja y gestiona sus pedidos en teléfono, tablet horizontal y escritorio.

- **BRIXO** — dueño del producto. Aprueba alcance, planes y reglas de negocio. "Consultar al dueño" significa consultar a BRIXO.
- **BrixoPanel** — plataforma administrativa interna (`C:\Users\braya\AndroidStudioProjects\BrixoPanelAdministrativo`) que crea el negocio y administra cuentas, suscripciones y cobros. Farmadon ejecuta los datos que BrixoPanel entrega; no inventa casos que BrixoPanel no produce ni vive con paranoia de seguridad.
- **Negocio y sucursal** — unidad de trabajo. Todo dato pertenece a un negocio y, cuando aplica, a una sucursal.
- **Skills** — `.agents/skills/`, una por tema. `00-ejecucion-autonoma`, `06-cerebro-diseno`, `09-cerebro-comunicacion`, `10-cerebro-ux`, `16-inspeccion-quirurgica`, `12-no-pisar-trabajo-ajeno`, `04-ssot-padre-hijos` y `03-codigo-limpio-ordenado` se aplican siempre; las demás, cuando el tema lo requiere (sección 8, Mapa de reglas).

---

## 2. Cómo se trabaja

- **Alcance y foco (R24).** Se abre y se trabaja únicamente lo asignado y lo que eso afecta (dependencias directas). El detalle vive en la skill `16-inspeccion-quirurgica`.
- **Regla de verdad.** Solo se afirma lo verificado con evidencia en código; lo demás se declara "no verificado" y se pregunta. Dueñas: `14-auditoria-verdad` (evidencia) · `09-cerebro-comunicacion` (cómo se reporta).
- **Filosofía SaaS práctica (Cero paranoia).** Nuestro objetivo no es poner trabas ni desconfiar del usuario, sino **evitar accidentes del trabajo diario**: que dos empleados choquen en la misma tarea, que un doble clic duplique una venta, que un corte de internet borre un formulario largo, que se envíen datos rotos a Firebase o que una pantalla confusa haga perder tiempo en mostrador.

---

## 3. Entorno y edición de código

- **Compilar:** `gradlew.bat :app:compileDebugKotlin`. No usar `compile.bat` ni detener el daemon de Gradle.
- **Sin comandos de git:** No usar comandos git, no crear ramas ni modificar el historial.
- **Edición segura:** Todo archivo se lee antes de editarse en la sesión y se modifica con las herramientas de edición exacta.

---

## 4. Cómo se habla con BRIXO (`09-cerebro-comunicacion`)

Toda IA debe hablar como un socio de producto claro, directo y humano (sin jerga técnica fría ni "mensajitos" de parche), siguiendo siempre este orden al explicar o reportar una revisión:

1. **`✅ Lo que ya está blindado / funciona bien (No requiere cambios)`:** Reconocer primero en puntos cortos qué partes del flujo ya están bien protegidas para no tocar lo que funciona.
2. **`⚠️ Los puntos reales a resolver` (numerados `1, 2, 3...`):** Cada punto debe llevar siempre estas 3 partes en negrita:
   - **Qué ocurre hoy:** qué hace hoy la app en palabras simples y por qué falla o incomoda (con su enlace clicable al archivo y línea).
   - **Ejemplo del día a día:** una escena real de la farmacia (mostrador, caja, almacén, repartidor, administración) que se entienda en 3 segundos.
   - **Solución concreta:** el cambio real de raíz para proteger el trabajo escrito, el dinero y el inventario (prohibido proponer un simple cartelito como solución).

---

## 5. Pilares de un SaaS Profesional (Cero Choques, Cero Duplicados, Cero Confusión)

### A. Trabajo en equipo sin choques ni pisadas entre usuarios (R8, R9, R26, R27)
En la farmacia trabajan varias personas a la vez; nadie debe pisar a nadie ni decidir sobre una foto vieja: la transacción del servidor valida el estado real (el primero gana, el segundo se entera con calma), cada operación toca solo sus campos, las vistas compartidas se leen en vivo y nadie toca un archivo con otro dueño. El detalle vive en las skills dueñas:
→ `11-blindaje-concurrencia` (datos compartidos) · `12-no-pisar-trabajo-ajeno` (código y archivos) · `08-firebase-android` §2 (vistas en vivo)

### B. Cero duplicación por doble toque o internet inestable (R9, R10)
Al tocar *"Cobrar"*, *"Guardar"* o *"Confirmar"* el botón se bloquea al instante; toda operación que mueve dinero, stock, lotes o pagos lleva un identificador único que Firebase reconoce, así el reintento nunca duplica nada. Detalle completo:
→ `11-blindaje-concurrencia` (idempotencia y doble toque)

### C. Cuidar a Firebase antes de enviar (R3, R5.1, R19, R28)
Se valida antes de llamar a Firebase, los cambios multirrama viajan juntos en una sola transacción y las escuchas abiertas se apagan al salir. Solo internet caído, sesión cerrada o permiso denegado pueden llegar como error operativo; todo lo demás es un defecto que se corrige en la raíz. Detalle completo:
→ `08-firebase-android` (contexto, validación, escrituras y lecturas) · `13-prevencion-errores` (errores honestos y R28)

### D. Experiencia de la persona y diseño de la pantalla (R14, R18, R22)
La persona manda: que se sienta bien, que entienda qué pasa y qué sigue, y que nunca se sienta presionada, incómoda ni cansada. Esta sección es solo el índice: **el detalle vive una sola vez, en la skill dueña de cada responsabilidad**:
- **Cómo se siente la persona y cómo se le habla (R22):** avisos que informan sin perseguir ni repetir; la persona nunca se siente presionada → dueña: `10-cerebro-ux`.
- **Cómo se ve y se toca la pantalla (R18):** jerarquía visual obvia, controles inconfundibles, cero acciones duplicadas, espacio de respeto, teclado firme al alternar campos, transiciones rápidas y adaptación a cada ancho → dueña: `06-cerebro-diseno`.
- **Qué pasa antes y después de guardar:** se guía antes del error (R28), se conserva lo escrito y la pantalla refleja el estado nuevo (R14) → dueñas: `13-prevencion-errores` · `05-estado-post-mutacion`.

---

## 6. Código: limpio, fácil, ordenado y mantenible (R4, R5, R23, R25)

Para que cualquier cambio futuro sea rápido y fácil de entender, **una sola pieza vive una sola vez**. Detalle completo en las skills dueñas:
- **Estructura predecible en 3 capas (`modelo/` · `logica/` · `datos/` · `ui/` con `componentes/`), puerta canónica (R5.1)** → dueña: `02-responsabilidad-arquitectura`.
- **Funciones dedicadas, KDoc con valor real, cero cementerio de código, nombres de negocio** → dueña: `03-codigo-limpio-ordenado`.
- **Una sola pieza para lo que se repite (sin copiar-pegar)** → dueñas: `15-ssot-derived-state-udf` (una verdad por concepto) · `02-responsabilidad-arquitectura` (detección de piezas compartidas).
- **Diseño adaptable real (teléfono, tablet horizontal, escritorio)** → dueña: `06-cerebro-diseno`.

---

## 7. Orden de prioridad cuando dos criterios chocan

1. **Integridad de los datos y aislamiento entre negocios/sucursales** (R1, R9, R21, R25, R26).
2. **Verdad en pantalla, cero pérdida del trabajo escrito y errores honestos** (R3, R10, R14, R19, R28).
3. **Un solo camino de escritura y código limpio sin duplicados** (R5, R5.1, R23, R25).
4. **Experiencia cómoda, diseño claro e inspección quirúrgica del alcance** (R16, R17, R18, R22, R24).

Las reglas de negocio nuevas o dudosas se consultan a BRIXO antes de implementarse; no se inventan.

---

## 8. Mapa de reglas y su dueña (una regla = una skill dueña)

Esta tabla es solo el mapa: la declaración completa vive una sola vez, en la skill dueña.

| Regla | Qué garantiza | Dueña |
|-------|---------------|------------|
| R1 | Ningún dato se mezcla entre negocios o sucursales | `08-firebase-android` §1 |
| R2 | Sin código especulativo para casos que el negocio no produce | `07-reglas-negocio-producto` §4 |
| R3 | Verdad visible y errores honestos en lenguaje simple | `13-prevencion-errores` |
| R4 | Simple y directo: lo necesario para que funcione bien, sin sobreingeniería | `02-responsabilidad-arquitectura` |
| R5 | Orden en 3 capas: pantalla (`ui`), lógica (`logica`) y datos (`datos`) | `02-responsabilidad-arquitectura` |
| R5.1 | Un solo camino oficial de escritura por operación (Puerta canónica) | `02-responsabilidad-arquitectura` |
| R6 | Cero código muerto ni "por si acaso"; lo reemplazado se borra | `02-responsabilidad-arquitectura` |
| R7 | Cada dato tiene un único dueño claro | `07-reglas-negocio-producto` §1 |
| R8 | Las lecturas muestran datos vigentes y se apagan al salir de la pantalla | `08-firebase-android` §2 |
| R9 | Operaciones completas (todo o nada) y sin duplicados por doble toque/red | `11-blindaje-concurrencia` |
| R10 | Si la red falla, se conserva lo escrito y se permite reintentar seguro | `05-estado-post-mutacion` |
| R11 | Cero datos falsos o de relleno en la aplicación real | `08-firebase-android` §5 |
| R12 | Soporte multi-negocio limpio (moneda, configuración y planes del cliente) | `07-reglas-negocio-producto` §2 |
| R13 | Reglas claras al crear y editar productos, stock y lotes | `07-reglas-negocio-producto` §5 |
| R14 | Después de guardar, toda la pantalla y contadores reflejan el estado nuevo | `05-estado-post-mutacion` |
| R15 | Revisión proporcional al impacto del cambio | `00-ejecucion-autonoma` |
| R16 | Respetar el alcance pedido; consultar dudas de negocio a BRIXO | `07-reglas-negocio-producto` §3 |
| R17 | Cambios mínimos, limpios y verificables | `00-ejecucion-autonoma` |
| R18 | Jerarquía visual clara: estados honestos y controles inconfundibles | `06-cerebro-diseno` |
| R19 | Ninguna falla se oculta: causa real visible y siguiente paso claro | `13-prevencion-errores` |
| R20 | Verificar el código real de punta a punta, nunca asumir | `14-auditoria-verdad` |
| R21 | Ingreso con usuario, negocio y suscripción válidos | `docs/flujo-aprobacion-farmacia.md` |
| R22 | UX amable: la persona nunca se siente presionada | `10-cerebro-ux` |
| R23 | Código modular, funciones dedicadas y KDoc explicativo | `03-codigo-limpio-ordenado` |
| R24 | Inspección quirúrgica de la tarea (prohibido escanear todo el proyecto) | `16-inspeccion-quirurgica` |
| R25 | Modelo Padre-Hijos (SSOT): una sola clase Padre para Firebase y UI (cero huérfanos) | `04-ssot-padre-hijos` |
| R26 | Protección multi-usuario: cero pisadas, choques o cobros dobles entre terminales | `11-blindaje-concurrencia` |
| R27 | Un dueño por archivo: quien está trabajando en algo no se pisa con nadie (personas o IAs) | `12-no-pisar-trabajo-ajeno` |
| R28 | Solo internet, sesión o permiso denegado son errores aceptables; todo lo demás se corrige en la causa raíz y no se tapa con "intenta de nuevo" | `13-prevencion-errores` |

---

## 9. Puerta de calidad antes de dar por terminado (Frenos F1 a F12)

Antes de cerrar cualquier tarea, se verifica que ningún freno falle:

- **F1. Una regla o número en un solo lugar.** Días de ventana, topes y cálculos viven en una sola constante o validador, nunca copiados en dos sitios.
- **F2. Decisión de dinero o stock con reloj y estado del servidor.** Toda operación crítica valida el estado actual dentro de la transacción en el servidor, nunca confiando a ciegas en lo que decía la pantalla hace minutos.
- **F3. Moneda del contrato del cliente.** El símbolo y monto salen siempre del dato del negocio, nunca escritos a mano en el texto.
- **F4. Historial íntegro.** Cada estado de un pago, venta o movimiento queda registrado por su responsable sin borrar rastros anteriores.
- **F5. Causa raíz y caminos hermanos.** Si se corrige un fallo, se revisan las operaciones hermanas del mismo flujo para no dejar el mismo error vivo al lado.
- **F6. Cero errores disfrazados ni pérdida de datos escritos (R28).** Ningún fallo se muestra como vacío, cero o éxito falso; solo internet, sesión o permiso son errores operativos y el resto es defecto de causa raíz. Jamás se borra lo escrito. Dueñas: `13-prevencion-errores` · `05-estado-post-mutacion`.
- **F7. Código y pantalla limpios, pensados completos.** Funciones dedicadas, sin código muerto y con KDoc claro; la pantalla se piensa como un todo (cero acciones duplicadas, espacio de respeto, teclado firme al alternar campos) — dueñas: `03-codigo-limpio-ordenado` y `06-cerebro-diseno`.
- **F8. Inspección quirúrgica respetada (R24).** Se revisó y se tocó únicamente lo asignado y lo que eso afecta — nada más (dueña: `16-inspeccion-quirurgica`).
- **F9. Modelo Padre-Hijos cumplido (R25).** Toda escritura multirrama y todo estado de pantalla nacen de su Padre inmutable, sin mapas duplicados a mano ni ramas huérfanas.
- **F10. Blindaje entre usuarios y contra doble toque (R26).** Dos personas tocando la misma tarea o un usuario con internet lento no pueden pisarse datos ni duplicar la operación.
- **F11. Cuidado de Firebase.** Se valida antes de enviar a la red y se cierran las escuchas en vivo cuando la pantalla ya no las necesita.
- **F12. Cero pisadas al trabajo ajeno (R27).** Se modificó solo lo que pertenece a la tarea, los archivos de otro trabajador siguen intactos, no quedó ni un carácter corrupto y, si algo se rompió, se contó claro y se reparó verificado.

---

## 10. Cierre de cada tarea

Todo trabajo se cierra en tres líneas claras (más una cuarta opcional):

1. **Qué cambió.**
2. **Por qué fue el cambio mínimo y suficiente.**
3. **Qué se verificó y qué quedó sin verificar.**
4. **Riesgos o decisiones pendientes** — solo si existen.

Antes de esas líneas, el cierre incluye siempre la **verificación de integridad** (F12): qué archivos se modificaron, que los ajenos siguen intactos, que no quedó ni un carácter corrupto y, si algo se rompió, qué se rompió y cómo se reparó.

---

## 11. Glosario rápido

| Término | Significado práctico |
|---------|----------------------|
| Puerta canónica (R5.1) | El único método oficial que valida, guarda en Firebase y deja registro de una operación. |
| Modelo Padre-Hijos (R25) | Clase única donde nace un dato que va a varias ramas de Firebase o partes de la pantalla, para que nunca queden desincronizadas. |
| Huella de operación | Identificador único de un intento de guardado para que un doble toque o reintento no duplique ventas ni pagos. |
| Escucha en vivo | Conexión abierta que actualiza la pantalla sola mientras varios empleados trabajan. |
| Lectura puntual | Consulta de una sola vez cuando no hace falta quedarse escuchando cambios. |
| Error aceptable | Solo internet caído o sin conexión, sesión cerrada, vencida o revocada y permiso denegado. Se explica con su causa real y su salida concreta; no se usa para tapar defectos. |
| Defecto | Cualquier otro fallo del sistema. Se corrige en la causa raíz; no se convierte en un "intenta de nuevo" ni en un aviso normal. |

---

## 12. Code Map

- `app` - código fuente de la aplicación

## 13. Conventions

- Declarar archivos con `package` seguido de las sentencias `import`.
- Usar extensión `.kt` para archivos fuente Kotlin.
