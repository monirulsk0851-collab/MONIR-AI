export default {
  async fetch(request, env) {
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "Content-Type": "application/json; charset=utf-8"
    };

    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    const url = new URL(request.url);
    if (url.pathname !== "/chat" || request.method !== "POST") {
      return new Response(JSON.stringify({ error: "Not found" }), { status: 404, headers: cors });
    }
    if (!env.GEMINI_API_KEY) {
      return new Response(JSON.stringify({ error: "Backend API key is not configured" }), { status: 503, headers: cors });
    }

    try {
      const body = await request.json();
      const message = typeof body.message === "string" ? body.message.trim() : "";
      if (!message || message.length > 8000) {
        return new Response(JSON.stringify({ error: "Message must be 1–8000 characters" }), { status: 400, headers: cors });
      }

      const model = env.GEMINI_MODEL || "gemini-2.5-flash";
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
            contents: [{ role: "user", parts: [{ text: message }] }],
            generationConfig: { temperature: 0.7, maxOutputTokens: 1024 }
          })
        }
      );

      const data = await upstream.json();
      if (!upstream.ok) {
        return new Response(JSON.stringify({ error: "AI provider request failed", detail: data.error?.message || "Unknown provider error" }), { status: 502, headers: cors });
      }
      const reply = data.candidates?.[0]?.content?.parts
        ?.map(part => part.text || "")
        .join("")
        .trim();
      if (!reply) {
        return new Response(JSON.stringify({ error: "AI provider returned no text" }), { status: 502, headers: cors });
      }
      return new Response(JSON.stringify({ reply }), { headers: cors });
    } catch (error) {
      return new Response(JSON.stringify({ error: "Invalid request or server error" }), { status: 400, headers: cors });
    }
  }
};
