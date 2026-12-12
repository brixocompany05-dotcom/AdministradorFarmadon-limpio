---
name: 02-inspeccion-quirurgica
description: Regla obligatoria de alcance quirúrgico (R24): inspeccionar y modificar solo la cadena exacta de la tarea, sus contratos compartidos (R25) y caminos hermanos (F5), prohibiendo explorar el proyecto completo o hacer refactors ajenos.
---

# 02 — Inspección Quirúrgica (R24)

## Regla de oro
Precisión de bisturí, nunca ceguera. Inspeccionar exactamente lo necesario para garantizar integridad de extremo a extremo, sin contaminar el contexto ni tocar código fuera del pedido.

---

## 1. Prohibido (Exploración indiscriminada)
- **No listar el proyecto:** Prohibido ejecutar `ls -R`, `tree`, `find` general o listar carpetas raíz para "entender el proyecto" (para eso existe `AGENTS.md` y las skills).
- **No hacer búsquedas ciegas:** Prohibido buscar términos genéricos en todo el repositorio. Toda búsqueda debe ser por **símbolo, archivo o paquete exacto**.
- **No abrir pantallas de referencia:** Prohibido abrir 4 o 5 archivos ajenos "para ver estilos"; usar los tokens y componentes del tema.
- **Cero refactors oportunistas:** Si encuentras código sucio o un bug en un archivo ajeno que no bloquea tu tarea, **no lo toques**. Anótalo en una línea al final del reporte.

---

## 2. Obligatorio (Trazabilidad vertical y rigor)
Seguir estrictamente este corte en 3 pasos:

1. **Punto de entrada:** Abrir directamente el archivo mencionado por el usuario o ubicarlo con una búsqueda exacta del símbolo/texto visible.
2. **Cadena vertical directa:** Descender solo por las importaciones reales del flujo:
   `Composable (ui/) ➔ ViewModel / Lógica (logica/) ➔ Repositorio / DataSource (datos/)`
3. **Expansión justificada (solo si aplica):**
   - **Contratos Padre (R25):** Si la tarea escribe en múltiples colecciones (ej. stock + ventas + caja), inspeccionar el contrato compartido para asegurar atomicidad y cero huérfanos.
   - **Caminos hermanos (F5):** Si corriges un bug con un gemelo directo (ej. anulación con devolución vs. sin devolución), inspeccionar ese hermano para no dejar el mismo fallo vivo.
   - **Pruebas del flujo:** Inspeccionar solo las pruebas unitarias ligadas a los archivos tocados.

---

## 3. Regla de edición
- Editar únicamente los archivos dentro de la cadena trazada en el punto 2.
- Si resolver la tarea exige tocar un módulo ajeno con dueño activo, detenerse y aplicar `17-no-pisar-trabajo-ajeno` (R27).

---

## 4. Verificación rápida antes de entregar (F8)
- ¿Trazaste la cadena completa hasta datos/contratos R25 sin explorar carpetas ajenas?
- ¿Revisaste si existe un camino hermano afectado (F5)?
- ¿Cada archivo modificado corresponde estrictamente a la tarea solicitada?
