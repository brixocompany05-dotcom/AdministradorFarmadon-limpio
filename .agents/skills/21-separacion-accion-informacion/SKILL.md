---
name: 21-separacion-accion-informacion
description: Regla obligatoria de coherencia visual en UI (Farmadon · BRIXO): prohíbe usar el color de acción principal (azul acento de botones) en elementos puramente informativos como burbujas de mensajes, nombres de remitentes, títulos o textos pasivos.
---

# Separación Estricta: Color de Acción vs. Información

## 1. Regla de Oro

**El color de acción principal (ej. `EstiloApple.acento` / azul de botones) es EXCLUSIVO para elementos interactivos y accionables** (botones primarios, enlaces clicables, botones de envío, CTAs).

**Está PROHIBIDO usar el color de acción en información pasiva:**
- Burbujas de mensajes enviados o recibidos en chats.
- Nombres de remitentes, agentes o usuarios (ej. `Brixocompany05`).
- Títulos informativos, subtítulos, horas, estados leídos o textos descriptivos sin acción al tacto.
- Contenedores o tarjetas informativas que no son botones.

## 2. Por qué existe esta regla

Cuando los mensajes, nombres y botones comparten el mismo azul fuerte:
1. El ojo no distingue en `0.1 s` qué se puede **tocar** y qué es solo **texto para leer**.
2. La pantalla se satura visualmente y pierde sobriedad profesional.

## 3. Cómo aplicarlo siempre

- **Acciones (`Ir a Inventario →`, `Enviar`, `Cobrar`, `+ DNI / RUC`):** Usan el color de acción (`EstiloApple.acento` o botón primario).
- **Información pasiva (mensajes propios, nombres de agentes, datos de lectura):** Usan tonos neutros de alta legibilidad (`EstiloApple.textoTitulo`, `EstiloApple.textoSecundario`, superficies neutras claras/oscuras con contraste limpio y borde sutil).
- **Avatares e identidad:** Usan iniciales con tipografía gruesa sobre gradiente propio, sin competir con los botones de acción.
