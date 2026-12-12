// Viora · PrecioHero — micro-backend GRATIS (Cloudflare Workers) que busca
// el precio de un producto en internet (Tavily) y devuelve los extractos
// relevantes + fuentes. La app (Gemini, sin grounding) extrae el rango de
// la presentación exacta desde esos extractos.
//
// La llave vive SOLO aquí como secreto (TAVILY_API_KEY): nunca en la app.
// Despliegue: ver README.md de esta carpeta.

const TAVILY_URL = "https://api.tavily.com/search";

function json(obj, status = 200) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    },
  });
}

function limpiarMonto(texto) {
  const v = parseFloat(texto.replace(",", "."));
  return Number.isFinite(v) ? v : -1;
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") return json({}, 204);

    const url = new URL(request.url);
    if (url.pathname !== "/precio") return json({ error: "ruta no encontrada" }, 404);

    const q = (url.searchParams.get("q") || "").trim();
    if (!q) return json({ error: "falta el parámetro q" }, 400);
    if (!env.TAVILY_API_KEY) return json({ error: "llave no configurada" }, 500);

    let data;
    try {
      const resp = await fetch(TAVILY_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${env.TAVILY_API_KEY}`,
        },
        body: JSON.stringify({
          query: q,
          max_results: 6,
          include_answer: false,
          search_depth: "basic",
        }),
      });
      if (!resp.ok) return json({ error: "busqueda no disponible" }, 502);
      data = await resp.json();
    } catch (e) {
      return json({ error: "busqueda no disponible" }, 502);
    }

    const principal = (q.toLowerCase().match(/[a-záéíóúñ]+/g) ?? [])
      .map((w) => w.normalize("NFD").replace(/[\u0300-\u036f]/g, ""))
      .find((w) => w.length >= 4 && !["precio", "farmacia", "peru", "para"].includes(w)) ?? "";

    const resultados = [];
    const precios = [];
    const preciosCercanos = [];
    for (const r of data.results ?? []) {
      const texto = `${r.title ?? ""} ${r.content ?? ""}`;
      const textoNorm = texto.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
      for (const m of texto.matchAll(/S\/\s?\d+(?:[.,]\d{2})?/g)) {
        // Ignora umbrales de cupones ("DESDE S/199") que ensucian el rango.
        const antes = texto.slice(Math.max(0, m.index - 30), m.index).toLowerCase();
        if (/desde\s*$/.test(antes)) continue;
        const v = limpiarMonto(m[0].replace("S/", "").trim());
        if (!(v > 0 && v < 100000)) continue;
        precios.push(v);
        const ini = Math.max(0, m.index - 140);
        if (principal && textoNorm.slice(ini, m.index + 20).includes(principal)) {
          preciosCercanos.push(v);
        }
      }
      if (r.url) {
        resultados.push({
          titulo: String(r.title ?? r.url).slice(0, 100),
          url: String(r.url),
          extracto: String(r.content ?? "").slice(0, 1000),
        });
      }
    }

    // Respaldo por regex cerca del producto, con recorte de extremos.
    const basePrecios = (preciosCercanos.length ? preciosCercanos : precios)
      .sort((a, b) => a - b);
    const recortados = basePrecios.length >= 4 ? basePrecios.slice(1, -1) : basePrecios;
    return json({
      min: recortados.length ? recortados[0] : -1,
      max: recortados.length ? recortados[recortados.length - 1] : -1,
      resultados: resultados.slice(0, 5),
      fuentes: resultados.slice(0, 3).map((r) => ({ titulo: r.titulo, url: r.url })),
    });
  },
};
