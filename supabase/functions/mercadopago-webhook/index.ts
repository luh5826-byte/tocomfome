// supabase/functions/mercadopago-webhook/index.ts
// Confirma pagamento exclusivamente via webhook (idempotente) e lança valores em ledger_entries.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }

  const supabase = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!
  );
  const mpToken = Deno.env.get("MERCADOPAGO_ACCESS_TOKEN");
  const body = await req.json();
  const paymentExternalId = String(body?.data?.id ?? body?.id ?? "");

  if (!paymentExternalId || !mpToken) {
    return new Response(JSON.stringify({ ignored: true }), { status: 200 });
  }

  // Consulta o pagamento diretamente na API oficial do Mercado Pago (evita payload forjado)
  const mpRes = await fetch(`https://api.mercadopago.com/v1/payments/${paymentExternalId}`, {
    headers: { Authorization: `Bearer ${mpToken}` }
  });
  if (!mpRes.ok) {
    return new Response("Failed to verify payment", { status: 502 });
  }
  const mpPayment = await mpRes.json();

  // Idempotência: se já estiver aprovado no banco, não processa novamente
  const { data: existing } = await supabase
    .from("payments")
    .select("id, order_id, status")
    .eq("external_id", paymentExternalId)
    .maybeSingle();

  if (!existing || existing.status === "approved") {
    return new Response(JSON.stringify({ ok: true, idempotent: true }), { status: 200 });
  }

  if (mpPayment.status === "approved") {
    await supabase
      .from("payments")
      .update({ status: "approved", raw_payload: mpPayment, updated_at: new Date().toISOString() })
      .eq("id", existing.id);

    const { data: order } = await supabase
      .from("orders")
      .update({ status: "paid", updated_at: new Date().toISOString() })
      .eq("id", existing.order_id)
      .select("id, restaurant_id, subtotal, delivery_fee, courier_payout, total")
      .single();

    if (order) {
      const { data: settings } = await supabase
        .from("settings")
        .select("platform_commission_percent, courier_min_payout")
        .eq("id", 1)
        .single();

      const commissionPct = Number(settings?.platform_commission_percent ?? 10) / 100;
      const minCourierPayout = Number(settings?.courier_min_payout ?? 6.0);
      const platformFee = Number((Number(order.subtotal) * commissionPct).toFixed(2));
      const courierAmount = Math.max(Number(order.courier_payout ?? minCourierPayout), minCourierPayout);
      const restaurantAmount = Number((Number(order.subtotal) - platformFee).toFixed(2));

      await supabase.from("ledger_entries").insert([
        { order_id: order.id, party: "restaurant", party_id: order.restaurant_id, amount: restaurantAmount },
        { order_id: order.id, party: "courier", party_id: null, amount: courierAmount },
        { order_id: order.id, party: "platform", party_id: null, amount: platformFee }
      ]);

      await supabase.from("order_status_history").insert({
        order_id: order.id,
        field_changed: "status",
        old_value: "awaiting_payment",
        new_value: "paid",
        reason: `Mercado Pago ${paymentExternalId}`
      });
    }
  }

  return new Response(JSON.stringify({ ok: true }), { status: 200 });
});
