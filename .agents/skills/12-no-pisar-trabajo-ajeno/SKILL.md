---
name: 12-no-pisar-trabajo-ajeno
description: Evita que dos trabajadores (personas o IAs) se pisen el mismo archivo, pantalla o dato en caliente. Úsala siempre que detectes que otra persona está trabajando en el mismo proyecto, o antes de cerrar cualquier tarea.
---

# No pisar el trabajo ajeno

## Propósito y autoridad

Que dos trabajadores —una persona y una IA, dos IAs o dos personas— puedan trabajar en el mismo proyecto al mismo tiempo sin que uno destruya el trabajo del otro.

**Autoridad temática:** esta skill es la autoridad del proyecto sobre propiedad de archivos, detección de trabajo en curso, coordinación entre trabajadores y reparación de daños.

**Fronteras (no se pisan entre skills):**
- `11-blindaje-concurrencia` (R26) protege las escrituras de **datos** compartidos (dos cajas cobrando a la vez, dos terminales restando stock). Esta skill protege el **código y el trabajo en curso**.
- `16-inspeccion-quirurgica` (R24) limita **qué** se toca; esta skill limita **a quién** le pertenece lo que se toca.
- `00-ejecucion-autonoma` coordina el trabajo; seguir "por otro lado" solo aplica cuando el bloqueo **no** viene de otro dueño vivo. Si viene de otro dueño, rige esta skill: detenerse y explicar.

---

## La regla, en una sola frase

**Una IA (o programador) trabaja únicamente su tarea, deja ÚNICAMENTE lo suyo limpio y funcionando, y jamás toca ni interfiere el trabajo de otro. Si lo del otro toca lo suyo, se detiene y explica por qué debe parar.**

De ahí salen los **tres escenarios obligatorios**. Ninguno admite atajos.

---

## Los tres escenarios (qué hacer en cada caso)

### Escenario 1 — Aparece un error que NO tiene nada que ver con tus cambios

**Qué significa:** hay otro agente trabajando. Un archivo que tú no tocaste rompe el build, cambió de fecha o desapareció; no es tu problema que resolver.

**Tu deber:**
1. **No lo toques.** No lo corrijas, no lo "acomodes" para que compile, no lo reviertas (ni con git) sin el visto bueno de BRIXO.
2. **Deja lo tuyo limpio y funcionando:** tus archivos compilan, tus pruebas del módulo que tocaste pasan, nada tuyo quedó roto ni a medias.
3. **Reporta el problema ajeno** con precisión (archivo, hora del cambio, qué rompe, qué necesitás) y **sigue por un camino que no lo toque**.

### Escenario 2 — Lo que el otro está cambiando SÍ afecta a lo tuyo

**Qué significa:** el archivo, el contrato compartido, las importaciones o el contexto que modifica el otro son la base sobre la que tu tarea escribe, compila o decide. Seguir sería decidir sobre una base inestable.

**Tu deber:**
1. **Te detienes.** No adaptas tu trabajo "a lo que haya", no sigues por otro lado cuando la vía depende de ese cambio, no fuerzas una solución encima del trabajo ajeno.
2. **Explicas por qué debes parar**, con estos datos:
   - qué estás haciendo tú y qué archivos ya tocaste;
   - qué está cambiando el otro (archivo, hora, módulo);
   - qué necesita tu tarea para continuar (decisión de BRIXO, orden de trabajo, que el otro termine o fusionar primero);
   - qué opción propones (esperar, coordinar turno, dividir la tarea, esperar al cierre del cambio ajeno).
3. **Nadie avanza pisando a nadie.** El trabajo pendiente se retoma cuando el otro termina o BRIXO ordena el camino.

### Escenario 3 — El build cae por el trabajo del otro

**Qué significa:** la compilación falla en archivos que tú no tocaste (y que no compilan solos). Insistir no arregla nada: cada recompilación en cadena acumula ruido, esconde el conflicto de fondo y contamina el juicio sobre qué está roto.

**Tu deber:**
1. **Compila para verificar lo tuyo, no como ritual.** Una compilación sirve para demostrar que tu módulo y sus pruebas quedaron bien; no se repite una y otra vez a ver si "mágicamente" pasa.
2. **No "acomodos" el código ajeno** para que el build pase, ni siquiera "solo una línea"; eso es pisar el trabajo del otro con licencia prestada.
3. **Entrega lo tuyo verificado y declara lo ajeno:** tus archivos listos, el fallo ajeno reportado con archivo y mensaje exacto. Que tu trabajo esté bien no es tu responsabilidad resolver el del vecino, pero sí es tu responsabilidad no encubrirlo ni dejarlo "medio verde".

---

## Cómo se detecta que hay otro dueño

Si aparece cualquiera de estas señales, **hay otro dueño** y rige esta skill completa:

1. El archivo **cambió de fecha/hora** después de que lo leíste.
2. El contenido que leíste **ya no está**: el otro guardó una versión sobre la tuya o al revés.
3. La **compilación falla en un archivo que tú no tocaste** (y ese archivo no compila solo).
4. Tu editor muestra el archivo **abierto con cambios sin guardar** (Android Studio) y el código difiere del disco.
5. Aparecen archivos **nuevos** de otro trabajador en el mismo módulo.

---

## Qué hacer, en orden (DETECTAR → PARAR → REPORTAR → COORDINAR)

1. **No sobrescribir.** Jamás se reescribe un archivo que cambió después de leerlo.
2. **No "arreglar" lo ajeno.** Aunque esté roto o parezca una línea: se reporta, no se toca.
3. **No reescribir archivos en bloque con scripts.** Un script masivo puede corromper acentos y sustituir caracteres en todo el archivo. Solo **edición exacta, punto por punto, con lectura UTF-8 explícita** y verificación posterior.
4. **No revertir archivos ajenos** (ni con git) sin el visto bueno de BRIXO. Restaurar el trabajo de otra persona también es pisarla.
5. **Reportar con precisión:** archivo, hora del cambio, qué cambió, qué propone quien necesita continuar y qué requiere resolver.
6. **Decidir el siguiente paso según el escenario:** seguir por otro lado **solo en el Escenario 1**; en el Escenario 2, **detenerse y explicar por qué**; en el Escenario 3, **verificar lo propio y reportar**, nunca insistir compilando.

---

## Verificación de integridad antes de cerrar (tu parte, completa)

Antes de dar por terminada cualquier tarea:

1. **Listar los archivos modificados** y confirmar que son **solo** los de la tarea y sus dependencias directas.
2. **Comprobar que los archivos ajenos siguen como estaban** (fecha de modificación y contenido).
3. **Barrer caracteres corruptos** en los archivos tocados: acentos rotos (letras acentuadas convertidas en dos caracteres), el signo de reemplazo, signos de interrogación en medio de una palabra y secuencias del tipo "A con tilde seguido de cedilla". Un archivo con el texto dañado no se entrega.
4. **Compilar y correr las pruebas del módulo tocado** — una pasada honesta, no un bucle — y confirmar que la lógica de negocio sigue igual (lo que se auditó se compara contra su versión anterior).

---

## Reparación de un daño propio

Si una IA daña un archivo (de la tarea o ajeno):

1. **Se detiene la cadena de cambios** sobre ese archivo: no se acumulan más parches.
2. **Se restaura desde la fuente de verdad más cercana**, en este orden:
   - el índice del repositorio (**solo con aprobación explícita de BRIXO**), o
   - reconstruyendo el contenido **desde los usos reales de la app** (imports, llamadas, contratos), que son la verdad que el código no puede mentir.
3. **Se verifica** con compilación, pruebas y lectura del texto resultante: no basta con que compile, tiene que **leerse bien**.
4. **Se cuenta en el cierre**, sin esconderlo: qué se rompió, qué se hizo y cómo se comprobó.

---

## Cómo se le habla a BRIXO

- **Sin defensas:** el daño se cuenta claro, con el archivo y la hora.
- **Con lo verificado:** "compila, N pruebas en verde, cero caracteres corruptos" vale más que "no pasa nada".
- **Con la siguiente acción concreta:** "recarga en tu IDE estos archivos" o "dime cuál de los dos caminos tomo".

---

## Por qué existe esta regla (para humanos y máquinas)

En Farmadon el fallo no se ve en la pantalla: una letra cambiada en un identificador, un acento roto o un archivo reescrito con otra codificación pueden tumbar la app entera **o, peor, dejar una regla de negocio equivocada** que nadie detecta hasta que una farmacia pierde mercadería. Frenar, explicar y coordinar cuesta minutos; deshacer una pisada costaría el trabajo de todos.
