import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const TELEGRAM_BOT_TOKEN = Deno.env.get("TELEGRAM_BOT_TOKEN") ?? "";
const TELEGRAM_WEBHOOK_SECRET = Deno.env.get("TELEGRAM_WEBHOOK_SECRET") ?? "";
const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

function formatRupiah(amount: number): string {
  return `Rp ${Math.abs(Math.round(amount)).toLocaleString("id-ID")}`;
}

function parseAmount(raw: string): number | null {
  const shortMatch = raw.match(/\b(\d{1,4})\s*(rb|ribu|k)\b/i);
  if (shortMatch) {
    return parseInt(shortMatch[1], 10) * 1000;
  }
  const plainMatch = raw.match(/\b(\d{1,3}(?:[.,]\d{3})+|\d{4,})\b/);
  if (plainMatch) {
    const digits = plainMatch[1].replace(/[.,]/g, "");
    const value = parseInt(digits, 10);
    return Number.isFinite(value) && value > 0 ? value : null;
  }
  return null;
}

function inferCategory(text: string): { id: string; label: string } {
  const lower = text.toLowerCase();
  if (/(makan|nasi|ayam|bakso|mie|soto|warteg|kantin)/.test(lower)) return { id: "makan", label: "Makan" };
  if (/(kopi|jajan|boba|snack|es|minum)/.test(lower)) return { id: "jajan", label: "Jajan & Kopi" };
  if (/(ojek|gojek|grab|bensin|parkir|tol|bus|kereta|transport)/.test(lower)) return { id: "transport", label: "Transport" };
  if (/(kost|kos|listrik|wifi|pulsa|kuota|ukt)/.test(lower)) return { id: "kost", label: "Kost & Tagihan" };
  if (/(bioskop|nonton|game|netflix|spotify|hiburan)/.test(lower)) return { id: "hiburan", label: "Hiburan" };
  if (/(belanja|baju|sepatu|shopee|tokopedia)/.test(lower)) return { id: "belanja", label: "Belanja" };
  return { id: "lainnya", label: "Lainnya" };
}

async function sendTelegramReply(chatId: number, text: string): Promise<void> {
  if (!TELEGRAM_BOT_TOKEN) return;
  await fetch(`https://api.telegram.org/bot${TELEGRAM_BOT_TOKEN}/sendMessage`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ chat_id: chatId, text }),
  });
}

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  const incomingSecret = req.headers.get("x-telegram-bot-api-secret-token") ?? "";
  if (TELEGRAM_WEBHOOK_SECRET && incomingSecret !== TELEGRAM_WEBHOOK_SECRET) {
    return new Response("Unauthorized", { status: 401 });
  }

  const update = await req.json();
  const message = update?.message;
  const chatId: number | undefined = message?.chat?.id;
  const username: string | null = message?.from?.username ?? null;
  const text: string = (message?.text ?? "").trim();

  if (!chatId || !text) {
    return new Response(JSON.stringify({ ok: true }), {
      headers: { "Content-Type": "application/json" },
    });
  }

  const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

  const startMatch = text.match(/^\/start(?:\s+(\d{6}))?$/i);
  if (startMatch) {
    const code = startMatch[1];
    if (!code) {
      await sendTelegramReply(
        chatId,
        "Halo! Buka aplikasi Cukup Sampai Gajian > Pengaturan > Hubungkan Telegram (1 Klik) untuk menautkan akunmu."
      );
      return new Response(JSON.stringify({ ok: true }));
    }

    const nowIso = new Date().toISOString();
    const { data: linkRow } = await supabase
      .from("telegram_links")
      .select("user_id, code_expires_at")
      .eq("link_code", code)
      .gt("code_expires_at", nowIso)
      .maybeSingle();

    if (!linkRow) {
      await sendTelegramReply(
        chatId,
        "Kode tidak valid atau sudah kedaluwarsa. Tekan Hubungkan Telegram lagi di aplikasi."
      );
      return new Response(JSON.stringify({ ok: true }));
    }

    await supabase
      .from("telegram_links")
      .update({
        chat_id: null,
        username: null,
        linked_at: null,
      })
      .eq("chat_id", chatId)
      .neq("user_id", linkRow.user_id);

    const { error: linkError } = await supabase
      .from("telegram_links")
      .update({
        chat_id: chatId,
        username,
        link_code: null,
        code_expires_at: null,
        linked_at: nowIso,
      })
      .eq("user_id", linkRow.user_id);

    if (linkError) {
      await sendTelegramReply(chatId, "Gagal menautkan Telegram, silakan coba lagi dari aplikasi.");
      return new Response(JSON.stringify({ ok: false }));
    }

    await sendTelegramReply(
      chatId,
      "Telegram berhasil terhubung! Contoh catat pengeluaran: makan 25rb nasi padang\nPerintah lain: sisa | hari ini | batal | bantuan"
    );
    return new Response(JSON.stringify({ ok: true }));
  }

  const { data: linked } = await supabase
    .from("telegram_links")
    .select("user_id")
    .eq("chat_id", chatId)
    .maybeSingle();

  if (!linked) {
    return new Response(JSON.stringify({ ok: true }), {
      headers: { "Content-Type": "application/json" },
    });
  }

  const userId = linked.user_id as string;
  const lower = text.toLowerCase();

  if (lower === "bantuan" || lower === "/help") {
    await sendTelegramReply(chatId, "Perintah: makan 25rb nasi padang | batal | sisa | hari ini");
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "batal" || lower === "/batal") {
    const { data: latest } = await supabase
      .from("transactions")
      .select("id, amount, merchant")
      .eq("user_id", userId)
      .eq("source", "telegram")
      .eq("deleted", false)
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();

    if (!latest) {
      await sendTelegramReply(chatId, "Tidak ada transaksi bot terakhir untuk dibatalkan.");
      return new Response(JSON.stringify({ ok: true }));
    }

    await supabase
      .from("transactions")
      .update({ deleted: true, updated_at: new Date().toISOString() })
      .eq("id", latest.id);

    await sendTelegramReply(chatId, `Dibatalkan: ${latest.merchant} ${formatRupiah(latest.amount)}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "sisa" || lower === "/sisa") {
    const { data: snap } = await supabase
      .from("forecast_snapshots")
      .select("run_out_on, payday_on")
      .eq("user_id", userId)
      .maybeSingle();

    if (!snap) {
      await sendTelegramReply(chatId, "Buka aplikasi dulu supaya perkiraan terbaru tersimpan.");
      return new Response(JSON.stringify({ ok: true }));
    }

    await sendTelegramReply(chatId, `Uang cukup sampai ${snap.run_out_on}. Gajian ${snap.payday_on}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "hari ini" || lower === "/hariini") {
    const today = new Date().toISOString().slice(0, 10);
    const { data: rows } = await supabase
      .from("transactions")
      .select("amount")
      .eq("user_id", userId)
      .eq("occurred_on", today)
      .eq("deleted", false);

    const total = (rows ?? []).reduce((sum, r) => sum + Number(r.amount ?? 0), 0);
    await sendTelegramReply(chatId, `Pengeluaran hari ini: ${formatRupiah(total)}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  const amount = parseAmount(text);
  if (!amount) {
    await sendTelegramReply(chatId, "Maaf, belum paham. Contoh: makan 25rb nasi padang");
    return new Response(JSON.stringify({ ok: true }));
  }

  const category = inferCategory(text);
  const note = text
    .replace(/\b\d{1,4}\s*(?:rb|ribu|k)\b/gi, "")
    .replace(/\b\d{1,3}(?:[.,]\d{3})+|\d{4,}\b/g, "")
    .trim();
  const merchant = note || category.label;
  const nowIso = new Date().toISOString();

  await supabase.from("transactions").insert({
    id: crypto.randomUUID(),
    user_id: userId,
    amount,
    category_id: category.id,
    merchant,
    source: "telegram",
    occurred_on: nowIso.slice(0, 10),
    created_at: nowIso,
    updated_at: nowIso,
    deleted: false,
  });

  await sendTelegramReply(
    chatId,
    `Tersimpan: ${category.label} ${formatRupiah(amount)} (${merchant}). Ketik batal untuk membatalkan.`
  );
  return new Response(JSON.stringify({ ok: true }), {
    headers: { "Content-Type": "application/json" },
  });
});
