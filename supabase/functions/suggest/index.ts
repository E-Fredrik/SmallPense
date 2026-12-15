import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

interface CutItemInput {
  category: string;
  current_daily: number;
  target_daily: number;
}

interface SuggestPayload {
  cuts: CutItemInput[];
  city?: string;
}

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  const payload = (await req.json()) as SuggestPayload;
  const cuts = Array.isArray(payload.cuts) ? payload.cuts : [];
  const city = payload.city ?? "Surabaya";
  const apiKey = Deno.env.get("LLM_API_KEY");
  const apiUrl = Deno.env.get("LLM_API_URL") ?? "https://api.openai.com/v1/chat/completions";
  const model = Deno.env.get("LLM_MODEL") ?? "gpt-4o-mini";

  if (!apiKey || cuts.length === 0) {
    const fallback = cuts.map((cut) => ({
      category: cut.category,
      title: `Hemat di ${cut.category}`,
      tip: `Jaga pengeluaran ${cut.category} maksimal Rp ${cut.target_daily.toLocaleString("id-ID")} per hari dengan memilih alternatif lebih hemat di ${city}.`,
    }));
    return new Response(JSON.stringify({ suggestions: fallback }), {
      headers: { "Content-Type": "application/json" },
    });
  }

  const prompt = [
    `Berikan 1 saran praktis berbahasa Indonesia yang singkat dan ramah untuk setiap kategori berikut di ${city}.`,
    "Jangan ubah angka batas harian. Kembalikan JSON: {\"suggestions\":[{\"category\":\"...\",\"title\":\"...\",\"tip\":\"...\"}]}",
    JSON.stringify(cuts),
  ].join("\n");

  const llmRes = await fetch(apiUrl, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${apiKey}`,
    },
    body: JSON.stringify({
      model,
      response_format: { type: "json_object" },
      messages: [
        { role: "system", content: "Kamu asisten keuangan ramah untuk mahasiswa Indonesia." },
        { role: "user", content: prompt },
      ],
    }),
  });

  if (!llmRes.ok) {
    const fallback = cuts.map((cut) => ({
      category: cut.category,
      title: `Hemat di ${cut.category}`,
      tip: `Batasi pengeluaran ${cut.category} hingga Rp ${cut.target_daily.toLocaleString("id-ID")} per hari.`,
    }));
    return new Response(JSON.stringify({ suggestions: fallback }), {
      headers: { "Content-Type": "application/json" },
    });
  }

  const data = await llmRes.json();
  const content = data?.choices?.[0]?.message?.content ?? "{\"suggestions\":[]}";
  return new Response(content, {
    headers: { "Content-Type": "application/json" },
  });
});
