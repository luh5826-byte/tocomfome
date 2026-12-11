// supabase/functions/create-pix-payment/index.ts
// Cria pagamento Pix no Mercado Pago e grava registro inicial em public.payments.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), { status: 405 });
  }

  const supabase = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!
  );
  const mpToken = Deno.env.get("MERCADOPAGO_ACCESS_TOKEN");
  if (!mpToken) {
    return new Response(JSON.stringify({ error: "MERCADOPAGO_ACCESS_TOKEN não configurado" }), { status: 500 });
  }

  const { order_id, payer_email } = await req.json();
  const { data: order, error } = await supabase
    .from("orders")
    .select("id, total, status")
    .eq("id", order_id)
    .single();

  if (error || !order) {
    return new Response(JSON.stringify({ error: "Pedido não encontrado" }), { status: 404 });
  }

  const mpRes = await fetch("https://api.mercadopago.com/v1/payments", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${mpToken}`,
      "Content-Type": "application/json",
      "X-Idempotency-Key": `tcf-${order.id}`
    },
    body: JSON.stringify({
      transaction_amount: Number(order.total),
      description: `Pedido TôComFome ${order.id}`,
      payment_method_id: "pix",
      payer: { email: payer_email || "cliente@tocomfome.com.br" },
      external_reference: order.id
    })
  });

  const mpData = await mpRes.json();
  if (!mpRes.ok) {
    return new Response(JSON.stringify({ error: "Erro Mercado Pago", details: mpData }), { status: 502 });
  }

  const qrCode = mpData.point_of_interaction?.transaction_data?.qr_code_base64 ?? null;
  const copyPaste = mpData.point_of_interaction?.transaction_data?.qr_code ?? null;

  await supabase.from("payments").insert({
    order_id: order.id,
    provider: "mercadopago",
    external_id: String(mpData.id),
    method: "pix",
    status: "pending",
    amount: order.total,
    pix_qr_code: qrCode,
    pix_copy_paste: copyPaste,
    raw_payload: mpData
  });

  return new Response(
    JSON.stringify({
      payment_id: mpData.id,
      qr_code_base64: qrCode,
      pix_copy_paste: copyPaste
    }),
    { headers: { "Content-Type": "application/json" } }
  );
});
