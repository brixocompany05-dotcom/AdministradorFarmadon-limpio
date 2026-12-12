# Viora · PrecioHero (backend gratis de precios)

Micro-backend en Cloudflare Workers (plan gratis, sin tarjeta) que busca el
precio de un producto en internet con Tavily y devuelve `{min, max, fuentes}`.
La llave de Tavily vive **solo aquí como secreto** — jamás en la app.

## Despliegue (una sola vez, ~5 minutos)

1. Crea tu cuenta gratis en **cloudflare.com** (plan Workers Free, sin tarjeta).
2. En tu PC, con Node.js instalado, entra a esta carpeta:

   ```powershell
   cd cloudflare\precios
   npx wrangler login
   npx wrangler secret put TAVILY_API_KEY
   # pega tu llave de Tavily cuando la pida (no la compartas por chat)
   npx wrangler deploy
   ```

3. Wrangler te dará la URL pública, algo como:
   `https://viora-precios.<tu-cuenta>.workers.dev`
4. En la **raíz del proyecto Android**, abre `local.properties` (no se sube a git)
   y agrega:

   ```properties
   PRECIO_BACKEND_URL=https://viora-precios.<tu-cuenta>.workers.dev
   ```

5. Recompila la app. Sin esa propiedad, el chat sigue sugiriendo solo con tu
   costo real (nunca se rompe).

## Seguridad

- La llave solo existe como secreto de Cloudflare (`wrangler secret`).
- Si alguna vez la pegaste fuera (chat, foto, etc.), genera una **nueva** en
  el dashboard de Tavily, vuelve a correr el paso 2 con la nueva y borra la vieja.
- La app solo conoce la URL pública del Worker, sin credenciales.

## Uso

`GET /precio?q=<producto + presentación + precio farmacia Perú>`

Respuesta: `{"min": 54.0, "max": 68.0, "fuentes": [{"titulo": "...", "url": "..."}]}`
o `{"min": -1, "max": -1, "fuentes": []}` si no hubo precio claro.
