export default {
  async fetch(request, env) {
    const headers = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    };

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers });
    }

    const url = new URL(request.url);
    if (url.pathname !== "/chat" || request.method !== "POST") {
      return new Response(JSON.stringify({ error: "Not found" }), { status: 404, headers });
    }

    if (!env.GEMINI_API_KEY || !env.GEMINI_MODEL) {
      return new Response(JSON.stringify({ error: "Backend is not configured: set GEMINI_API_KEY and GEMINI_MODEL" }), { status: 503, headers });
    }

    try {
      const body = await request.json();
      const message = typeof body.message === "string" ? body.message.trim() : "";
      if (!message || message.length > 8000) {
        return new Response(JSON.stringify({ error: "Message must be 1–8000 characters" }), { status: 400, headers });
      }

      const contents = [];
      const history = Array.isArray(body.history) ? body.history.slice(-10) : [];
      for (const item of history) {
        if (!item || typeof item.text !== "string") continue;
        const text = item.text.trim().slice(0, 8000);
        if (!text) continue;
        const role = item.role === "assistant" ? "model" : item.role === "user" ? "user" : null;
        if (!role) continue;
        if (contents.length && contents[contents.length - 1].role === role) {
          contents[contents.length - 1].parts[0].text += "\n" + text;
        } else {
          contents.push({ role, parts: [{ text }] });
        }
      }
      if (contents.length && contents[contents.length - 1].role === "user") {
        contents[contents.length - 1].parts[0].text += "\n" + message;
      } else {
        contents.push({ role: "user", parts: [{ text: message }] });
      }

      const model = env.GEMINI_MODEL;
      const upstream = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY
          },
          body: JSON.stringify({
            systemInstruction: {
              parts: [{ text: "You are MONIR AI, a helpful, safe, friendly assistant. Reply in Bengali when the user writes Bengali; otherwise use the user's language." }]
            },
            contents,
            generationConfig: { maxOutputTokens: 1024 }
          })
        }
      );

      const data = await upstream.json().catch(() => ({}));
      if (!upstream.ok) {
        const detail = typeof data.error?.message === "string" ? data.error.message : "Unknown provider error";
        return new Response(JSON.stringify({ error: "AI provider request failed", detail }), { status: 502, headers });
      }

      const reply = data.candidates?.[0]?.content?.parts
        ?.map(part => typeof part.text === "string" ? part.text : "")
        .join("")
        .trim();

      if (!reply) {
        return new Response(JSON.stringify({ error: "AI provider returned no text" }), { status: 502, headers });
      }

      return new Response(JSON.stringify({ reply }), { status: 200, headers });
    } catch {
      return new Response(JSON.stringify({ error: "Invalid request or server error" }), { status: 400, headers });
    }
  }
};
