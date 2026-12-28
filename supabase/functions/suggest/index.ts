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

interface SuggestionItem {
  category: string;
  title: string;
  tip: string;
}

const MAX_CUTS = 20;
const AUTH_TIMEOUT_MS = 3000;
const LLM_TIMEOUT_MS = 8000;
const DEFAULT_API_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
const DEFAULT_MODEL = "gemini-flash-latest";

async function hasAuthenticatedUser(req: Request): Promise<boolean> {
  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) return false;
  const token = authHeader.slice(7).trim();
  if (!token) return false;

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseKey = Deno.env.get("SUPABASE_ANON_KEY") ?? Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !supabaseKey) return false;

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), AUTH_TIMEOUT_MS);
  try {
    const res = await fetch(`${supabaseUrl.replace(/\/+$/, "")}/auth/v1/user`, {
      method: "GET",
      signal: controller.signal,
      headers: {
        Authorization: `Bearer ${token}`,
        apikey: supabaseKey,
      },
    });
    if (!res.ok) return false;
    const user = (await res.json()) as { id?: unknown };
    return typeof user?.id === "string" && user.id.length > 0;
  } catch {
    return false;
  } finally {
    clearTimeout(timeoutId);
  }
}

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function sanitizeCuts(raw: unknown): CutItemInput[] {
  if (!Array.isArray(raw)) return [];
  const valid: CutItemInput[] = [];
  for (const item of raw.slice(0, MAX_CUTS)) {
    if (!item || typeof item !== "object") continue;
    const rec = item as Record<string, unknown>;
    const category = typeof rec.category === "string" ? rec.category.trim() : "";
    const currentDaily = typeof rec.current_daily === "number" ? Math.round(rec.current_daily) : NaN;
    const targetDaily = typeof rec.target_daily === "number" ? Math.round(rec.target_daily) : NaN;
    if (!category || !Number.isFinite(currentDaily) || !Number.isFinite(targetDaily)) continue;
    if (currentDaily < 0 || targetDaily < 0) continue;
    valid.push({
      category: category.slice(0, 60),
      current_daily: currentDaily,
      target_daily: targetDaily,
    });
  }
  return valid;
}

function buildFallback(cuts: CutItemInput[], city: string): SuggestionItem[] {
  return cuts.map((cut) => ({
    category: cut.category,
    title: `Hemat di ${cut.category}`,
    tip: `Jaga pengeluaran ${cut.category} maksimal Rp ${cut.target_daily.toLocaleString("id-ID")} per hari dengan memilih alternatif lebih hemat di ${city}.`,
  }));
}

function parseSuggestions(content: string): SuggestionItem[] {
  try {
    const parsed = JSON.parse(content) as { suggestions?: unknown };
    if (!Array.isArray(parsed.suggestions)) return [];
    const items: SuggestionItem[] = [];
    for (const entry of parsed.suggestions) {
      if (!entry || typeof entry !== "object") continue;
      const rec = entry as Record<string, unknown>;
      const category = typeof rec.category === "string" ? rec.category.trim() : "";
      const title = typeof rec.title === "string" ? rec.title.trim() : "";
      const tip = typeof rec.tip === "string" ? rec.tip.trim() : "";
      if (category && title && tip) {
        items.push({ category, title, tip });
      }
    }
    return items;
  } catch {
    return [];
  }
}

serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method Not Allowed" }, 405);
  }

  let payload: SuggestPayload;
  try {
    payload = (await req.json()) as SuggestPayload;
  } catch {
    return jsonResponse({ error: "Invalid JSON payload" }, 400);
  }

  const cuts = sanitizeCuts(payload?.cuts);
  const city = typeof payload?.city === "string" && payload.city.trim().length > 0
    ? payload.city.trim().slice(0, 60)
    : "Surabaya";

  if (cuts.length === 0) {
    return jsonResponse({ suggestions: [], source: "fallback" });
  }

  const isAuthenticated = await hasAuthenticatedUser(req);
  if (!isAuthenticated) {
    return jsonResponse({ suggestions: buildFallback(cuts, city), source: "fallback" });
  }

  const apiKey = Deno.env.get("LLM_API_KEY");
  const apiUrl = Deno.env.get("LLM_API_URL") || DEFAULT_API_URL;
  const model = Deno.env.get("LLM_MODEL") || DEFAULT_MODEL;

  if (!apiKey) {
    return jsonResponse({ suggestions: buildFallback(cuts, city), source: "fallback" });
  }

  const prompt = [
    `Berikan 1 saran praktis berbahasa Indonesia yang singkat dan ramah untuk setiap kategori berikut di ${city}.`,
    "Jangan ubah angka batas harian. Kembalikan JSON: {\"suggestions\":[{\"category\":\"...\",\"title\":\"...\",\"tip\":\"...\"}]}",
    JSON.stringify(cuts),
  ].join("\n");

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), LLM_TIMEOUT_MS);

  try {
    const llmRes = await fetch(apiUrl, {
      method: "POST",
      signal: controller.signal,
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
      return jsonResponse({ suggestions: buildFallback(cuts, city), source: "fallback" });
    }

    const data = await llmRes.json();
    const content = typeof data?.choices?.[0]?.message?.content === "string"
      ? data.choices[0].message.content
      : "";
    const suggestions = parseSuggestions(content);

    if (suggestions.length === 0) {
      return jsonResponse({ suggestions: buildFallback(cuts, city), source: "fallback" });
    }

    return jsonResponse({ suggestions, source: "llm" });
  } catch {
    return jsonResponse({ suggestions: buildFallback(cuts, city), source: "fallback" });
  } finally {
    clearTimeout(timeoutId);
  }
});
