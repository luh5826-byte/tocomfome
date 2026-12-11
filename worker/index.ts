import { createClient } from "@supabase/supabase-js";

const SUPABASE_URL = process.env.NEXT_PUBLIC_SUPABASE_URL;
const SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY;

if (!SUPABASE_URL || !SERVICE_ROLE_KEY) {
  console.error("Defina NEXT_PUBLIC_SUPABASE_URL e SUPABASE_SERVICE_ROLE_KEY no .env antes de iniciar o worker.");
  process.exit(1);
}

const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false }
});

/**
 * Roda a cada 5 segundos:
 * 1. Marca ofertas pendentes cujo expires_at já venceu como 'expired'.
 * 2. Chama dispatch_order(order_id) para oferecer ao próximo entregador da fila.
 */
async function tickExpiredOffers() {
  const { data: expired, error } = await supabase
    .from("dispatch_offers")
    .update({ status: "expired", responded_at: new Date().toISOString() })
    .eq("status", "pending")
    .lte("expires_at", new Date().toISOString())
    .select("id, order_id");

  if (error) {
    console.error("[worker] Erro ao expirar ofertas:", error.message);
    return;
  }

  for (const offer of expired ?? []) {
    console.log(`[worker] Oferta ${offer.id} expirada. Redespachando pedido ${offer.order_id}...`);
    const { data, error: rpcErr } = await supabase.rpc("dispatch_order", { p_order_id: offer.order_id });
    if (rpcErr) {
      console.error(`[worker] Erro no dispatch_order(${offer.order_id}):`, rpcErr.message);
    } else {
      console.log(`[worker] Resultado dispatch_order(${offer.order_id}):`, data);
    }
  }
}

console.log("[worker] TôComFome Dispatch Worker iniciado (intervalo: 5s).");
setInterval(tickExpiredOffers, 5000);
tickExpiredOffers();
