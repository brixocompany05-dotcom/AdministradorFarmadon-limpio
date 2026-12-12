---
name: 05-reglas-negocio-producto
description: Constitución de negocio y producto de Farmadon (BRIXO): propiedad de datos (R7), configuración multi-cliente (R12), alcance aprobado (R16), cero defensas especulativas (R2), ciclo de vida de productos (R13) y prevención de estados imposibles.
---

# 05 — Reglas de Negocio y Producto (Farmadon · BRIXO)

## Regla madre
Estas reglas definen qué está permitido hacer en Farmadon y qué debe consultarse obligatoriamente al dueño (BRIXO). Se aplican a cualquier cambio, incluso si parece puramente técnico. Nunca se inventa una regla de negocio, un permiso, un formato fiscal ni una opción imposible para "completar" una tarea.

---

## 1. Estímulos y Frenos Automáticos
Si detectas cualquiera de estas señales al diseñar o programar, DETENTE y aplica la regla de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Una consulta o pantalla de BRIXO lee ventas, stock o clientes de una farmacia | **STOP (R7).** Prohibido cruzar propiedad de datos; solo existe acceso excepcional de soporte con aprobación expresa. |
| Estás escribiendo moneda (S/), IGV (18%), zona horaria o formato fijo en el código | **PARAMETRIZA (R12).** Léelo de la configuración de farmacia/sucursal/producto o del documento congelado; nunca lo asumas universal. |
| Falta definir un monto, límite, firma o regla de negocio | **CONSULTA (R16).** Detén el avance y pregunta al dueño. Prohibido completar por analogía con otro módulo. |
| Estás agregando límites de intentos, candados o bloqueos "por si acaso" nadie pidió | **ELIMINA (R2).** Cero defensas especulativas; mantén solo el aislamiento entre farmacias y las reglas vigentes. |
| Una pantalla deja elegir algo que luego el sistema va a rechazar (ej. mes futuro) | **BLOQUEA EN ORIGEN.** Quita la opción inválida del selector o filtro; nunca la ofrezcas para mostrar un error después. |
| Al editar un producto con historial se permite cambiar su identidad física | **PROTEGE (R13).** Bloquea los campos de identidad física si el producto ya tiene actividad registrada. |
| Al poner una sede en mantenimiento, el sistema habilita cupo para crear otra | **CORRIGE.** Mantenimiento no libera cupo del plan; solo eliminar la sede libera lugar. |

---

## 2. Reglas de Negocio Innegociables

### A. Propiedad de los datos (R7)
- Cada farmacia es dueña exclusiva de sus datos operativos: ventas, inventario, stock, lotes y clientes.
- BRIXO administra únicamente plataforma, planes, suscripciones y cobros. No consulta datos operativos de farmacias por defecto.
- Cualquier acceso excepcional de soporte requiere aprobación, se limita estrictamente a lo necesario y nunca se convierte en consulta abierta.
- Prohibido crear roles, permisos o reglas nuevas sin aprobación expresa del dueño.

### B. Multi-cliente y configuración real (R12)
- Moneda, zona horaria, límites, condiciones, precios, alertas y formatos provienen siempre de la configuración real (farmacia, sucursal o producto) o quedan congelados en el documento histórico que representa la verdad de la operación.
- Prohibido inventar países, monedas, impuestos o reglas fiscales. La normativa fiscal de un país vive en su módulo dedicado; nunca se disfraza de regla universal.

### C. Alcance aprobado y cero analogías (R16)
- Las restricciones de un plan aprobado se respetan exactamente en textos, ubicación, orden, pantallas y límites.
- Prohibido ampliar alcance o modificar reglas del servidor, permisos, planes u otros módulos por iniciativa propia.
- Si una decisión de negocio o caso límite no está definido, se detiene el trabajo y se consulta al dueño.

### D. Sin defensas especulativas (R2)
- No agregar candados, límites de intentos ni verificaciones de intrusos fuera del objetivo solicitado.
- Sí son obligatorios siempre: el aislamiento estricto entre farmacias, la validación del contexto activo y las reglas existentes contra acceso a datos ajenos.
- Todo problema nuevo de seguridad o negocio detectado se propone al dueño antes de implementarse.

### E. Crear y editar productos e identidad física (R13)
- **Simetría obligatoria:** Crear y editar aplican las mismas reglas. Si un cambio no es válido, no se ofrece como opción.
- **Marca atómica de actividad:** Toda operación que agregue, reduzca, mueva o ajuste stock o lotes debe marcar al producto como con actividad dentro de la misma transacción atómica de inventario. (Referencia técnica: usar el helper canónico de actividad en la capa de datos; ningún flujo de inventario omite esta marca).
- **Campos editables vs. protegidos (base aprobable por el dueño):**

| Categoría | Campos | Regla cuando existe actividad de stock/lotes |
| :--- | :--- | :--- |
| Descriptivos (no reescriben historia) | Nombre comercial, descripción/notas, categoría, ubicación en anaquel, estado de catálogo, precio de venta vigente | Editables siempre (sin alterar documentos ya emitidos). |
| Identidad física (definen qué es el producto) | Código de barras / SKU principal, principio activo y concentración, forma farmacéutica, presentación base y factor de conversión (ej. caja × 10 blísters) | Protegidos (solo lectura) mientras exista actividad registrada. |

(Nota para BRIXO: ajustar esta tabla si algún campo específico debe cambiar de columna; el agente nunca deduce campos adicionales por analogía).

### F. Sin estados imposibles en pantalla (alineado con R33)
- Una pantalla nunca ofrece lo que no puede ocurrir. El límite se aplica donde nace la elección (selector, formulario, filtro) y se muestra como límite natural, no como error posterior ni estado extraño.
- Si un límite no está definido, se consulta al dueño; no se inventa ni se disimula.
- **Regla de cupo de sedes:** Una sede en mantenimiento sigue existiendo y ocupando su lugar en el plan. Solo eliminar la sede libera cupo.
- **Cruce:** Esta regla complementa la sección Prevenir de `14-ahorro-trabajo-usuario` (R33).

---

## 3. Contraste Rápido (Prohibido vs. Correcto)
- **Mal:** Mostrar meses futuros en el selector de historial y mostrar una alerta roja "No hay datos futuros" cuando el usuario los elige.
- **Bien:** El selector de mes llega únicamente hasta el mes actual; los meses futuros no existen como opción.
- **Mal:** Liberar un cupo del plan cuando la farmacia pone una sucursal en mantenimiento.
- **Bien:** Mantener el cupo ocupado mientras la sucursal exista; solo su eliminación habilita crear una nueva.

---

## 4. Freno de Auditoría Pre-Entrega
Antes de dar por terminado cualquier cambio, verificar:

- [ ] **Propiedad (R7):** No cruza farmacias ni sucursales; BRIXO no accede a datos operativos sin autorización.
- [ ] **Multi-cliente (R12):** Moneda, formatos, impuestos y límites salen de configuración real o documento congelado.
- [ ] **Alcance y sobriedad (R16 · R2):** Sin permisos, roles, reglas nuevas ni defensas especulativas agregadas por cuenta propia.
- [ ] **Productos (R13):** Crear y editar aplican las mismas reglas; campos de identidad física protegidos si hay actividad y marca atómica garantizada.
- [ ] **Cero estados imposibles:** Ninguna pantalla ofrece una opción que el sistema va a rechazar después.
- [ ] **Cero suposiciones:** Todo dato o límite faltante se consultó al dueño en lugar de inventarse.
