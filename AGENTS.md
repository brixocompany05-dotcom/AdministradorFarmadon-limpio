# AGENTS.md — FARMADON

## Propósito

Farmadon es el software que el personal de una farmacia usa para ventas, inventario, stock y demás operaciones diarias.

BRIXO es el dueño del producto y BrixoPanel administra las cuentas de farmacia, suscripciones, cobros y políticas. Farmadon ejecuta esas reglas sin inventar información ni cambiar el alcance aprobado.

La prioridad siempre es:

1. Datos correctos y separados por farmacia y sucursal.
2. Operaciones completas y repetibles de forma segura.
3. Pantallas claras, veloces y honestas.
4. Arquitectura simple, sin trabajo innecesario.
5. Evidencia real antes de afirmar que algo funciona.

Cuando dos reglas se contradigan, gana la que protege la integridad de datos y el aislamiento. Si la contradicción necesita una decisión de negocio, se pregunta al dueño; no se adivina.

---

## Reglas obligatorias

### R1. Aislamiento entre farmacias y sucursales

Cada lectura y escritura debe identificar la farmacia actual. Cuando el dato pertenezca a una sucursal, también debe identificar y comprobar la sucursal.

- No se muestran datos de otra farmacia.
- No se muestran ni modifican datos de una sucursal que no corresponde al contexto autorizado.
- No se mezclan, duplican, sobrescriben ni pierden datos entre contextos.
- El aislamiento se comprueba en la aplicación y en las reglas del servidor.
- Si el contexto falta o no coincide, la operación se detiene y se explica la causa.

### R2. Sin defensas especulativas

No se agregan candados, límites de intentos, verificaciones de intrusos ni defensas para anticipar ataques que no forman parte del objetivo.

Sí son obligatorios la separación entre farmacias, la validación del contexto y las reglas existentes que impiden acceder a datos ajenos. En datos nuevos, el aislamiento entre farmacias es obligatorio (R1); cualquier regla de servidor se propone al dueño y no se aplica sin aprobación. No se crean permisos, roles ni reglas nuevas sin aprobación expresa del dueño.

### R3. Verdad visible y errores honestos

Toda acción termina en un resultado visible y verdadero: éxito confirmado por el servidor, error real con causa y siguiente paso, cancelación consciente, o estado pendiente claramente identificado. No se finge un guardado, no se convierte un error en vacío o éxito, no se muestran datos viejos como actuales ni se tragan excepciones. El detalle vive en `estado-post-mutacion`, `prevencion-errores` y `firebase-android`.

### R4. Arquitectura mínima

Antes de crear una clase, capa o servicio se explica qué problema actual resuelve. La solución debe ser fácil de leer, cambiar y probar hoy.

### R5. Responsabilidades claras

Interfaz, estado, lógica y datos se separan cuando tienen responsabilidades distintas, sin división artificial por líneas o estructura rígida (detalle en `02-responsabilidad-arquitectura`).

### R6. Sin arquitectura por “si acaso”

No se construye escalabilidad ni plataformas hipotéticas. Se reutiliza lo existente y se evita el refactor oportunista.

### R7. Propiedad de los datos

Cada farmacia es dueña de sus datos operativos: ventas, inventario, stock y clientes.

BRIXO administra la plataforma, los planes, las suscripciones y los cobros. No accede por defecto a los datos operativos ni a los clientes de una farmacia. Cualquier acceso excepcional para soporte debe estar aprobado, limitado a lo necesario y no convertirse en una vía general de consulta.

### R8. Verdad vigente

Cada vista define si su dato es escucha en vivo, recarga o lectura puntual, y antes de escribir se vuelve a comprobar el estado actual. Al salir o cambiar de contexto se cancelan las lecturas y se descartan las respuestas tardías. El detalle vive en `firebase-android`.

### R9. Integridad de Firestore

Escrituras multi-documento: juntas o ninguna. `serverTimestamp()` nunca dentro de arreglos ni `arrayUnion()`. Un lote enviado no es una operación confirmada. El detalle vive en `firebase-android` y `blindaje-concurrencia`.

### R10. Resiliencia de red

No se declara falta de conexión antes de que Firebase confirme ese problema; el reintento sigue el comportamiento de Firebase (detalle en `firebase-android`).

### R11. Datos sin relleno

No se siembran datos de ejemplo ni se inventan cuentas, saldos, fechas, estados ni alertas. El vacío real se muestra como vacío; un error no se presenta como vacío. Las pruebas usan datos aislados que nunca se inyectan en Firestore real (detalle en `firebase-android` y `06-cerebro-diseno`).

### R12. Multi-cliente

Moneda, zona horaria, límites, condiciones, precios, alertas y formatos vienen de la configuración de la farmacia, sucursal o producto, o se congelan en el documento que representa la verdad del negocio.

No se inventan países, monedas, impuestos ni reglas fiscales. Las reglas fiscales de un país viven en su módulo correspondiente; no se disfrazan de una regla universal.

### R13. Crear y Editar productos

Crear y Editar comparten las mismas reglas. Si un cambio no es válido, no se ofrece como disponible. Los cambios descriptivos siguen editables si no reescriben la historia; los campos de identidad física se protegen mientras exista actividad. El nombre comercial sigue editable.

Cuando una operación agrega, reduce, mueve o ajusta stock o lotes, debe marcar la actividad del producto mediante `ActividadProductoHelper` dentro del flujo común de escritura y de forma atómica (detalle en `firebase-android`). Ningún flujo de inventario puede omitir esa marca.

> **Pendiente del dueño:** la lista concreta de campos protegidos aún no está documentada en el módulo de producto. No se inventa por analogía.

### R14. Mutaciones y estado posterior

Toda mutación se bloquea mientras está en proceso, se ejecuta contra el estado actual, clasifica el resultado y deja la pantalla en el estado nuevo: sin reabrir con Atrás lo ya consumido. El detalle vive en `estado-post-mutacion` y `blindaje-concurrencia`.

### R15. Auditoría proporcional

Se realiza una auditoría profunda cuando el cambio toca datos, dinero, inventario, usuarios, sucursales, permisos o varios módulos. Un cambio local se revisa en proporción a su impacto.

La auditoría sigue la acción completa: entrada, pantalla, estado, lógica, datos, escuchas, errores, navegación y consecuencias. No se declara “todo bien” si falta un camino importante por revisar.

### R16. Alcance aprobado

Las restricciones de un plan aprobado se aplican a ese plan: textos, ubicación, orden, pantallas y límites.

No se amplía el alcance; no se cambian reglas del servidor, permisos, planes ni otros módulos por iniciativa propia. Si una decisión de negocio, un monto, un caso límite o una firma no está definida, se detiene el trabajo y se pregunta al dueño.

### R17. Cambios mínimos y verificables

No se cambian partes no relacionadas para “mejorarlas” o porque parezcan más modernas. Se realizan los cambios necesarios para resolver el objetivo y se evitan regresiones.

Compilar no demuestra que la lógica, los datos o la experiencia sean correctos. La evidencia debe cubrir el flujo real y declarar lo que no se pudo verificar.

---

## Límites de interfaz

La interfaz se diseña para tablet horizontal, escritorio y ventanas grandes: contexto visible, sin texto cortado ni solapamientos, acciones principales visibles y bloqueadas mientras se procesan. El detalle vive en la skill `06-cerebro-diseno`.

## Formas de comunicación

Al personal de farmacia se explica en lenguaje sencillo; al dueño técnico, con ruta, línea y evidencia. No se promete una solución no verificada. El detalle vive en la skill `09-cerebro-comunicacion`.

---

## Skills del proyecto

La ruta oficial es `.agents/skills/`. `00-ejecucion-autonoma` se usa siempre. Las demás skills se leen completas y se usan solo cuando el tema lo requiere.

- `00-ejecucion-autonoma`: coordina el trabajo completo sin repetir reglas de otras skills.
- `cerebro-pensamiento`: analiza intención, consecuencias, alternativas y alcance.
- `06-cerebro-diseno`: guía la interfaz para pantallas grandes y productividad.
- `prevencion-errores`: previene errores y deja recuperación clara.
- `auditoria-verdad` (carpeta `14-auditoria-verdad`): audita módulos y cambios con impacto real.
- `firebase-android`: protege contexto, frescura, lecturas, escrituras y errores de Firebase.
- `02-responsabilidad-arquitectura`: mantiene responsabilidades claras sin fragmentación artificial.
- `09-cerebro-comunicacion`: explica hallazgos de forma humana o técnica según la audiencia.
- `estado-post-mutacion`: gobierna el ciclo de una acción que cambia datos.
- `blindaje-concurrencia`: protege escrituras compartidas, repeticiones y conflictos.

### Activación

- Siempre: `00-ejecucion-autonoma` como guía de trabajo.
- Firebase o datos que pueden envejecer: `firebase-android`.
- Datos, dinero, stock, pagos o cambios de estado: `estado-post-mutacion`.
- Operaciones compartidas o simultáneas: `blindaje-concurrencia`.
- Pantallas y experiencia: `06-cerebro-diseno`.
- Arquitectura o refactor: `02-responsabilidad-arquitectura`.
- Prevención y recuperación: `prevencion-errores`.
- Pensamiento de producto: `cerebro-pensamiento`.
- Auditoría o impacto cruzado: `auditoria-verdad` (carpeta `14-auditoria-verdad`).
- Comunicación: `09-cerebro-comunicacion`.

La profundidad se ajusta al impacto. Un cambio documental o local no necesita una auditoría completa.

## Entorno de compilación

- No usar `compile.bat`.
- Para Kotlin usar `gradlew.bat :app:compileDebugKotlin` sin matar el daemon.
- Una tarea solo de documentación o reglas no requiere compilación.

## Cierre

Al terminar, informar en tres líneas (más una cuarta opcional):

1. Qué cambió.
2. Por qué fue el cambio mínimo y suficiente.
3. Qué se verificó y qué quedó sin verificar.
4. Riesgos o decisiones pendientes — solo si existen.

No inventar pruebas, resultados ni certeza. No se usan comandos git.

---

## Nunca romper

- Aislamiento entre farmacias y sucursales.
- Verdad de los datos.
- Guardado completo o nulo.
- Ausencia de duplicados por repetición.
- Errores visibles y causa veraz.
- Alcance aprobado y evidencia real.
