import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const GOWA_BASE_URL = Deno.env.get("GOWA_BASE_URL") ?? "https://gowa.bryanfd.site";
const GOWA_BASIC_USER = Deno.env.get("GOWA_BASIC_USER") ?? "";
const GOWA_BASIC_PASS = Deno.env.get("GOWA_BASIC_PASS") ?? "";
const WEBHOOK_SECRET = Deno.env.get("WHATSAPP_WEBHOOK_SECRET") ?? "";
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

async function sendGowaReply(phone: string, message: string): Promise<void> {
  const authHeader = GOWA_BASIC_USER
    ? `Basic ${btoa(`${GOWA_BASIC_USER}:${GOWA_BASIC_PASS}`)}`
    : "";
  await fetch(`${GOWA_BASE_URL}/send/message`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...(authHeader ? { Authorization: authHeader } : {}),
    },
    body: JSON.stringify({ phone, message }),
  });
}

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  const incomingSecret = req.headers.get("x-webhook-secret") ?? "";
  if (WEBHOOK_SECRET && incomingSecret !== WEBHOOK_SECRET) {
    return new Response("Unauthorized", { status: 401 });
  }

  const payload = await req.json();
  const rawPhone: string = payload?.from ?? payload?.sender ?? payload?.phone ?? "";
  const phone = rawPhone.replace(/@s\.whatsapp\.net$/i, "").trim();
  const text: string = (payload?.message?.text ?? payload?.text ?? payload?.body ?? "").trim();

  if (!phone || !text) {
    return new Response(JSON.stringify({ ok: true }), {
      headers: { "Content-Type": "application/json" },
    });
  }

  const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

  const linkMatch = text.match(/^link\s+(\d{6})$/i);
  if (linkMatch) {
    const code = linkMatch[1];
    const nowIso = new Date().toISOString();
    const { data: linkRow } = await supabase
      .from("whatsapp_links")
      .select("user_id, code_expires_at")
      .eq("link_code", code)
      .gt("code_expires_at", nowIso)
      .maybeSingle();

    if (!linkRow) {
      await sendGowaReply(phone, "Kode tidak valid atau sudah kedaluwarsa. Buat kode baru di aplikasi.");
      return new Response(JSON.stringify({ ok: true }));
    }

    await supabase
      .from("whatsapp_links")
      .update({
        phone_number: phone,
        link_code: null,
        code_expires_at: null,
        linked_at: nowIso,
      })
      .eq("user_id", linkRow.user_id);

    await sendGowaReply(phone, "WhatsApp berhasil terhubung. Contoh catat: makan 25rb nasi padang");
    return new Response(JSON.stringify({ ok: true }));
  }

  const { data: linked } = await supabase
    .from("whatsapp_links")
    .select("user_id")
    .eq("phone_number", phone)
    .maybeSingle();

  if (!linked) {
    await sendGowaReply(phone, "Nomor belum terhubung. Buka Pengaturan di aplikasi untuk membuat kode LINK.");
    return new Response(JSON.stringify({ ok: true }));
  }

  const userId = linked.user_id as string;
  const lower = text.toLowerCase();

  if (lower === "bantuan") {
    await sendGowaReply(phone, "Perintah: makan 25rb nasi padang | batal | sisa | hari ini");
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "batal") {
    const { data: latest } = await supabase
      .from("transactions")
      .select("id, amount, merchant")
      .eq("user_id", userId)
      .eq("source", "whatsapp")
      .eq("deleted", false)
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();

    if (!latest) {
      await sendGowaReply(phone, "Tidak ada transaksi WhatsApp terakhir untuk dibatalkan.");
      return new Response(JSON.stringify({ ok: true }));
    }

    await supabase
      .from("transactions")
      .update({ deleted: true, updated_at: new Date().toISOString() })
      .eq("id", latest.id);

    await sendGowaReply(phone, `Dibatalkan: ${latest.merchant} ${formatRupiah(latest.amount)}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "sisa") {
    const { data: snap } = await supabase
      .from("forecast_snapshots")
      .select("run_out_on, payday_on")
      .eq("user_id", userId)
      .maybeSingle();

    if (!snap) {
      await sendGowaReply(phone, "Buka aplikasi dulu supaya perkiraan terbaru tersimpan.");
      return new Response(JSON.stringify({ ok: true }));
    }

    await sendGowaReply(phone, `Uang cukup sampai ${snap.run_out_on}. Gajian ${snap.payday_on}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  if (lower === "hari ini") {
    const today = new Date().toISOString().slice(0, 10);
    const { data: rows } = await supabase
      .from("transactions")
      .select("amount")
      .eq("user_id", userId)
      .eq("occurred_on", today)
      .eq("deleted", false);

    const total = (rows ?? []).reduce((sum, r) => sum + Number(r.amount ?? 0), 0);
    await sendGowaReply(phone, `Pengeluaran hari ini: ${formatRupiah(total)}.`);
    return new Response(JSON.stringify({ ok: true }));
  }

  const amount = parseAmount(text);
  if (!amount) {
    await sendGowaReply(phone, "Maaf, belum paham. Contoh: makan 25rb nasi padang");
    return new Response(JSON.stringify({ ok: true }));
  }

  const category = inferCategory(text);
  const note = text.replace(/\b\d{1,4}\s*(?:rb|ribu|k)\b/gi, "").replace(/\b\d{1,3}(?:[.,]\d{3})+|\d{4,}\b/g, "").trim();
  const merchant = note || category.label;
  const nowIso = new Date().toISOString();

  await supabase.from("transactions").insert({
    id: crypto.randomUUID(),
    user_id: userId,
    amount,
    category_id: category.id,
    merchant,
    source: "whatsapp",
    occurred_on: nowIso.slice(0, 10),
    created_at: nowIso,
    updated_at: nowIso,
    deleted: false,
  });

  await sendGowaReply(
    phone,
    `Tersimpan: ${category.label} ${formatRupiah(amount)} (${merchant}). Ketik batal untuk membatalkan.`
  );
  return new Response(JSON.stringify({ ok: true }), {
    headers: { "Content-Type": "application/json" },
  });
});
