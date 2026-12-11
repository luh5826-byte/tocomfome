"use client";

import { useState } from "react";
import { LiveMap } from "@/components/LiveMap";

interface PendingCourier {
  id: string;
  name: string;
  plate: string;
  vehicle: string;
  approved: boolean;
}

interface LiveOrder {
  id: string;
  restaurant: string;
  customer: string;
  deliveryStatus: "searching" | "courier_assigned" | "failed_dispatch";
  courierName?: string;
}

export default function AdminPanelPage() {
  const [couriers, setCouriers] = useState<PendingCourier[]>([
    { id: "c1", name: "Lucas Motoboy", plate: "ABC-1D23", vehicle: "Moto 160cc", approved: true },
    { id: "c2", name: "Carlos Entrega", plate: "XYZ-9K88", vehicle: "Moto 150cc", approved: false }
  ]);

  const [orders, setOrders] = useState<LiveOrder[]>([
    { id: "TCF-4821", restaurant: "Reserva Burger & Grill", customer: "João Silva", deliveryStatus: "failed_dispatch" },
    { id: "TCF-4822", restaurant: "Pizzaria Bella Reserva", customer: "Ana Paula", deliveryStatus: "courier_assigned", courierName: "Lucas Motoboy" }
  ]);

  const [settings, setSettings] = useState({
    dispatchRadiusKm: 5,
    fallbackRadiusKm: 8,
    offerTimeoutSeconds: 30,
    commissionPercent: 10,
    courierMinPayout: 6.0,
    deliveryPerKmFee: 1.5
  });
  const [savedMsg, setSavedMsg] = useState<string | null>(null);

  function approveCourier(id: string) {
    setCouriers((prev) => prev.map((c) => (c.id === id ? { ...c, approved: true } : c)));
  }

  function assignManual(orderId: string, courierName: string) {
    setOrders((prev) =>
      prev.map((o) =>
        o.id === orderId ? { ...o, deliveryStatus: "courier_assigned", courierName } : o
      )
    );
  }

  return (
    <div style={{ minHeight: "100vh", background: "#F7F7F7" }}>
      <header style={{ background: "#EA1D2C", color: "#fff", padding: "16px 24px", display: "flex", justifyContent: "space-between", alignItems: "center" }}>
        <div>
          <strong style={{ fontSize: 20 }}>TôComFome • Painel Admin</strong>
          <div style={{ fontSize: 12, opacity: 0.9 }}>Operação ao vivo • Reserva - PR</div>
        </div>
        <span style={{ background: "rgba(255,255,255,0.2)", padding: "6px 12px", borderRadius: 999, fontSize: 12, fontWeight: 700 }}>
          Mínimo entregador: R$ {settings.courierMinPayout.toFixed(2).replace(".", ",")}
        </span>
      </header>

      <main style={{ maxWidth: 1100, margin: "24px auto", padding: "0 16px", display: "grid", gap: 20 }}>
        <LiveMap />

        {/* Pedidos ao vivo & Atribuição manual */}
        <section style={{ background: "#fff", borderRadius: 14, padding: 20, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
          <h2 style={{ marginBottom: 12 }}>Pedidos ao Vivo &amp; Despacho Manual</h2>
          <div style={{ display: "grid", gap: 10 }}>
            {orders.map((order) => (
              <div key={order.id} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", padding: 14, borderRadius: 12, border: order.deliveryStatus === "failed_dispatch" ? "2px solid #EA1D2C" : "1px solid #EAEAEA", background: order.deliveryStatus === "failed_dispatch" ? "#FFF5F5" : "#fff", flexWrap: "wrap", gap: 10 }}>
                <div>
                  <strong>{order.id}</strong> — {order.restaurant} → {order.customer}
                  <div style={{ fontSize: 13, color: "#717171", marginTop: 2 }}>
                    Status entrega: <strong>{order.deliveryStatus}</strong>
                    {order.courierName ? ` • Entregador: ${order.courierName}` : ""}
                  </div>
                </div>
                {order.deliveryStatus === "failed_dispatch" && (
                  <button
                    onClick={() => assignManual(order.id, "Lucas Motoboy")}
                    style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "8px 14px", borderRadius: 8, fontWeight: 700, cursor: "pointer" }}
                  >
                    Atribuir Lucas Motoboy manualmente
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>

        {/* Aprovação de entregadores */}
        <section style={{ background: "#fff", borderRadius: 14, padding: 20, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
          <h2 style={{ marginBottom: 12 }}>Entregadores (Aprovação CNH / Placa)</h2>
          <div style={{ display: "grid", gap: 10 }}>
            {couriers.map((c) => (
              <div key={c.id} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", padding: 12, border: "1px solid #EAEAEA", borderRadius: 10 }}>
                <div>
                  <strong>{c.name}</strong> • {c.vehicle} • Placa {c.plate}
                </div>
                {c.approved ? (
                  <span style={{ color: "#1B873F", fontWeight: 700, fontSize: 13 }}>Aprovado</span>
                ) : (
                  <button
                    onClick={() => approveCourier(c.id)}
                    style={{ background: "#1B873F", color: "#fff", border: "none", padding: "8px 14px", borderRadius: 8, fontWeight: 700, cursor: "pointer" }}
                  >
                    Aprovar entregador
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>

        {/* Configurações de taxas e despacho */}
        <section style={{ background: "#fff", borderRadius: 14, padding: 20, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
          <h2 style={{ marginBottom: 12 }}>Configurações da Plataforma (Reserva - PR)</h2>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))", gap: 12 }}>
            <label style={{ display: "grid", gap: 4, fontSize: 13 }}>
              <span>Repasse mínimo entregador (R$)</span>
              <input
                type="number"
                step="0.5"
                value={settings.courierMinPayout}
                onChange={(e) => setSettings({ ...settings, courierMinPayout: Number(e.target.value) })}
                style={{ padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
              />
            </label>
            <label style={{ display: "grid", gap: 4, fontSize: 13 }}>
              <span>Raio inicial (km)</span>
              <input
                type="number"
                value={settings.dispatchRadiusKm}
                onChange={(e) => setSettings({ ...settings, dispatchRadiusKm: Number(e.target.value) })}
                style={{ padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
              />
            </label>
            <label style={{ display: "grid", gap: 4, fontSize: 13 }}>
              <span>Raio fallback (km)</span>
              <input
                type="number"
                value={settings.fallbackRadiusKm}
                onChange={(e) => setSettings({ ...settings, fallbackRadiusKm: Number(e.target.value) })}
                style={{ padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
              />
            </label>
            <label style={{ display: "grid", gap: 4, fontSize: 13 }}>
              <span>Tempo da oferta (segundos)</span>
              <input
                type="number"
                value={settings.offerTimeoutSeconds}
                onChange={(e) => setSettings({ ...settings, offerTimeoutSeconds: Number(e.target.value) })}
                style={{ padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
              />
            </label>
            <label style={{ display: "grid", gap: 4, fontSize: 13 }}>
              <span>Comissão plataforma (%)</span>
              <input
                type="number"
                value={settings.commissionPercent}
                onChange={(e) => setSettings({ ...settings, commissionPercent: Number(e.target.value) })}
                style={{ padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
              />
            </label>
          </div>
          <div style={{ marginTop: 14, display: "flex", alignItems: "center", gap: 12 }}>
            <button
              onClick={() => setSavedMsg("Configurações salvas localmente (prontas para sincronizar com public.settings).")}
              style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "10px 18px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
            >
              Salvar Configurações
            </button>
            {savedMsg && <span style={{ fontSize: 13, color: "#1B873F" }}>{savedMsg}</span>}
          </div>
        </section>
      </main>
    </div>
  );
}
