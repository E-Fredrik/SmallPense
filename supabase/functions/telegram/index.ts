import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const AUTH_TIMEOUT_MS = 3000;
const TELEGRAM_API_TIMEOUT_MS = 8000;
const LINK_CODE_TTL_MS = 10 * 60 * 1000;

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function generateSixDigitCode(): string {
  const bytes = new Uint32Array(1);
  crypto.getRandomValues(bytes);
  return String(100000 + (bytes[0] % 900000));
}

async function resolveAuthenticatedUserId(req: Request): Promise<string | null> {
  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7).trim();
  if (!token) return null;

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseKey = Deno.env.get("SUPABASE_ANON_KEY") ?? Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !supabaseKey) return null;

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
    if (!res.ok) return null;
    const user = (await res.json()) as { id?: unknown };
    return typeof user?.id === "string" && user.id.length > 0 ? user.id : null;
  } catch {
    return null;
  } finally {
    clearTimeout(timeoutId);
  }
}

async function sendTelegramReply(botToken: string, chatId: number, text: string): Promise<void> {
  if (!botToken) return;
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), TELEGRAM_API_TIMEOUT_MS);
  try {
    await fetch(`https://api.telegram.org/bot${botToken}/sendMessage`, {
      method: "POST",
      signal: controller.signal,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ chat_id: chatId, text }),
    });
  } catch {
    return;
  } finally {
    clearTimeout(timeoutId);
  }
}

function buildDeepLink(botUsername: string, code: string): string | null {
  const clean = botUsername.replace(/^@/, "").trim();
  if (!clean) return null;
  return `https://t.me/${clean}?start=${code}`;
}

serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method Not Allowed" }, 405);
  }

  let body: Record<string, unknown>;
  try {
    body = (await req.json()) as Record<string, unknown>;
  } catch {
    return jsonResponse({ error: "Invalid JSON payload" }, 400);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  if (!supabaseUrl || !serviceRoleKey) {
    return jsonResponse({ error: "Server configuration incomplete" }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceRoleKey);
  const action = typeof body.action === "string" ? body.action : null;

  if (action === "create_link_code" || action === "unlink") {
    const userId = await resolveAuthenticatedUserId(req);
    if (!userId) {
      return jsonResponse({ error: "Unauthorized" }, 401);
    }

    if (action === "unlink") {
      const { error } = await supabase
        .from("telegram_links")
        .update({
          chat_id: null,
          username: null,
          link_code: null,
          code_expires_at: null,
          linked_at: null,
        })
        .eq("user_id", userId);

      if (error) {
        return jsonResponse({ error: "Failed to unlink Telegram" }, 500);
      }
      return jsonResponse({ ok: true });
    }

    const code = generateSixDigitCode();
    const expiresAt = new Date(Date.now() + LINK_CODE_TTL_MS).toISOString();
    const { error } = await supabase
      .from("telegram_links")
      .upsert(
        {
          user_id: userId,
          link_code: code,
          code_expires_at: expiresAt,
        },
        { onConflict: "user_id" }
      );

    if (error) {
      return jsonResponse({ error: "Failed to generate link code" }, 500);
    }

    const botUsername = Deno.env.get("TELEGRAM_BOT_USERNAME") ?? "";
    return jsonResponse({
      code,
      expires_at: expiresAt,
      deep_link: buildDeepLink(botUsername, code),
    });
  }

  const webhookSecret = Deno.env.get("TELEGRAM_WEBHOOK_SECRET") ?? "";
  const incomingSecret = req.headers.get("x-telegram-bot-api-secret-token") ?? "";
  if (!webhookSecret || !timingSafeEqual(incomingSecret, webhookSecret)) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }

  const botToken = Deno.env.get("TELEGRAM_BOT_TOKEN") ?? "";
  const message = body.message as Record<string, unknown> | undefined;
  const chat = message?.chat as Record<string, unknown> | undefined;
  const from = message?.from as Record<string, unknown> | undefined;
  const chatId = typeof chat?.id === "number" ? chat.id : undefined;
  const chatType = typeof chat?.type === "string" ? chat.type : "";
  const username = typeof from?.username === "string" ? from.username : null;
  const text = typeof message?.text === "string" ? message.text.trim() : "";

  if (!chatId || !text || chatType !== "private") {
    return jsonResponse({ ok: true });
  }

  const startMatch = text.match(/^\/start(?:\s+(\d{6}))?$/i);
  if (startMatch) {
    const code = startMatch[1];
    if (!code) {
      await sendTelegramReply(
        botToken,
        chatId,
        "Halo! Buka aplikasi SmallPense > Pengaturan > Hubungkan Telegram untuk mendapatkan tautan 1 klik."
      );
      return jsonResponse({ ok: true });
    }

    const nowIso = new Date().toISOString();
    const { data: candidate } = await supabase
      .from("telegram_links")
      .select("user_id")
      .eq("link_code", code)
      .gt("code_expires_at", nowIso)
      .maybeSingle();

    if (!candidate) {
      await sendTelegramReply(
        botToken,
        chatId,
        "Kode tidak valid atau sudah kedaluwarsa. Buat kode baru dari aplikasi SmallPense."
      );
      return jsonResponse({ ok: true });
    }

    await supabase
      .from("telegram_links")
      .update({
        chat_id: null,
        username: null,
        linked_at: null,
      })
      .eq("chat_id", chatId)
      .neq("user_id", candidate.user_id);

    const { data: claimed, error: claimError } = await supabase
      .from("telegram_links")
      .update({
        chat_id: chatId,
        username,
        link_code: null,
        code_expires_at: null,
        linked_at: nowIso,
      })
      .eq("user_id", candidate.user_id)
      .eq("link_code", code)
      .gt("code_expires_at", nowIso)
      .select("user_id")
      .maybeSingle();

    if (claimError || !claimed) {
      await sendTelegramReply(
        botToken,
        chatId,
        "Kode sudah terpakai atau kedaluwarsa. Buat kode baru dari aplikasi SmallPense."
      );
      return jsonResponse({ ok: true });
    }

    await sendTelegramReply(
      botToken,
      chatId,
      "Telegram berhasil terhubung dengan akun SmallPense kamu."
    );
    return jsonResponse({ ok: true });
  }

  const { data: linked } = await supabase
    .from("telegram_links")
    .select("user_id")
    .eq("chat_id", chatId)
    .not("linked_at", "is", null)
    .maybeSingle();

  if (!linked) {
    return jsonResponse({ ok: true });
  }

  await sendTelegramReply(
    botToken,
    chatId,
    "Akun SmallPense kamu sudah terhubung. Perintah pencatatan pengeluaran akan segera aktif."
  );
  return jsonResponse({ ok: true });
});
