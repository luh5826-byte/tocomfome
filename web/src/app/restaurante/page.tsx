"use client";

import { useEffect, useRef, useState } from "react";

type KitchenStatus = "pending" | "accepted" | "preparing" | "ready" | "rejected";
type DeliveryMode = "auto_dispatch" | "own_courier";

interface OrderItem {
  name: string;
  qty: number;
  price: number;
  notes?: string;
}

interface Order {
  id: string;
  customerName: string;
  address: string;
  payment: string;
  items: OrderItem[];
  subtotal: number;
  deliveryFee: number;
  total: number;
  kitchenStatus: KitchenStatus;
  deliveryMode: DeliveryMode;
  prepMinutes?: number;
  createdAt: string;
}

interface MenuItem {
  id: string;
  category: string;
  name: string;
  price: number;
  available: boolean;
}

const INITIAL_ORDERS: Order[] = [
  {
    id: "TCF-4821",
    customerName: "João Silva",
    address: "Av. Coronel Rogério Borba, 210 - Centro, Reserva - PR",
    payment: "Pix (Pago)",
    items: [
      { name: "X-Reserva Artesanal", qty: 2, price: 28.9, notes: "1 sem cebola" },
      { name: "Coca-Cola Lata 350ml", qty: 2, price: 6.0 }
    ],
    subtotal: 69.8,
    deliveryFee: 6.0,
    total: 75.8,
    kitchenStatus: "pending",
    deliveryMode: "auto_dispatch",
    createdAt: "Agora"
  }
];

const INITIAL_MENU: MenuItem[] = [
  { id: "m1", category: "Hambúrgueres", name: "X-Reserva Artesanal", price: 28.9, available: true },
  { id: "m2", category: "Hambúrgueres", name: "Smash Duplo Cheddar", price: 24.9, available: true },
  { id: "m3", category: "Bebidas", name: "Coca-Cola Lata 350ml", price: 6.0, available: true }
];

function playAlertBeep() {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = "sine";
    osc.frequency.value = 880;
    gain.gain.value = 0.2;
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.35);
  } catch {
    // Navegador bloqueou áudio antes da interação do usuário
  }
}

const STATUS_LABEL: Record<KitchenStatus, string> = {
  pending: "Novo pedido",
  accepted: "Aceito (despachando)",
  preparing: "Em preparo",
  ready: "Pronto p/ retirada",
  rejected: "Recusado"
};

export default function RestaurantPanelPage() {
  const [isOpen, setIsOpen] = useState(true);
  const [soundEnabled, setSoundEnabled] = useState(false);
  const [tab, setTab] = useState<"orders" | "menu">("orders");
  const [orders, setOrders] = useState<Order[]>(INITIAL_ORDERS);
  const [selectedId, setSelectedId] = useState<string>(INITIAL_ORDERS[0].id);
  const [prepMinutes, setPrepMinutes] = useState<number>(25);
  const [menu, setMenu] = useState<MenuItem[]>(INITIAL_MENU);
  const [newItemName, setNewItemName] = useState("");
  const [newItemPrice, setNewItemPrice] = useState("");

  const selected = orders.find((o) => o.id === selectedId) ?? orders[0];
  const knownIdsRef = useRef<Set<string>>(new Set(INITIAL_ORDERS.map((o) => o.id)));

  useEffect(() => {
    let active = true;
    async function syncOrders() {
      try {
        const res = await fetch("/api/orders", { cache: "no-store" });
        if (!res.ok) return;
        const data = await res.json();
        if (!active || !Array.isArray(data.orders)) return;
        const incoming: Order[] = data.orders;
        const hasNew = incoming.some((o) => !knownIdsRef.current.has(o.id));
        incoming.forEach((o) => knownIdsRef.current.add(o.id));
        setOrders(incoming);
        if (hasNew && soundEnabled) playAlertBeep();
      } catch {
        // Mantém estado atual em caso de oscilação de rede
      }
    }
    syncOrders();
    const timer = setInterval(syncOrders, 3000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [soundEnabled]);

  async function updateOrder(id: string, patch: Partial<Order>) {
    setOrders((prev) => prev.map((o) => (o.id === id ? { ...o, ...patch } : o)));
    try {
      await fetch("/api/orders", {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          id,
          kitchenStatus: patch.kitchenStatus,
          prepMinutes: patch.prepMinutes,
          deliveryStatus: patch.deliveryMode === "own_courier" ? "own_courier" : undefined
        })
      });
    } catch {
      // Ignora erro transitório
    }
  }

  async function simulateNewOrder() {
    try {
      const res = await fetch("/api/orders", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          restaurantName: "Reserva Burger & Grill",
          customerName: "Maria Oliveira",
          address: "Rua Marcílio Dias, 95 - Centro, Reserva - PR",
          payment: "Pix (Pago)",
          items: [{ name: "Smash Duplo Cheddar", qty: 1, price: 24.9 }],
          subtotal: 24.9,
          deliveryFee: 6.0
        })
      });
      if (res.ok) {
        const { order } = await res.json();
        knownIdsRef.current.add(order.id);
        setOrders((prev) => [order, ...prev]);
        setSelectedId(order.id);
        if (soundEnabled) playAlertBeep();
      }
    } catch {
      // Fallback silencioso
    }
  }

  function addMenuItem() {
    const price = Number(newItemPrice.replace(",", "."));
    if (!newItemName.trim() || Number.isNaN(price) || price <= 0) return;
    setMenu((prev) => [
      ...prev,
      { id: `m-${Date.now()}`, category: "Lanches", name: newItemName.trim(), price, available: true }
    ]);
    setNewItemName("");
    setNewItemPrice("");
  }

  return (
    <div style={{ minHeight: "100vh", display: "flex", flexDirection: "column" }}>
      {/* Topo estilo Gestor de Pedidos iFood */}
      <header style={{ background: "#EA1D2C", color: "#fff", padding: "14px 24px", display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 12 }}>
        <div>
          <strong style={{ fontSize: 20 }}>TôComFome • Gestor de Pedidos</strong>
          <div style={{ fontSize: 12, opacity: 0.9 }}>Reserva Burger &amp; Grill • Reserva - PR</div>
        </div>
        <div style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
          <button
            onClick={() => {
              setSoundEnabled(true);
              playAlertBeep();
            }}
            style={{ background: soundEnabled ? "#1B873F" : "#fff", color: soundEnabled ? "#fff" : "#EA1D2C", border: "none", padding: "8px 14px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
          >
            {soundEnabled ? "Som ativado" : "Ativar alerta sonoro"}
          </button>
          <button
            onClick={() => setIsOpen((v) => !v)}
            style={{ background: isOpen ? "#1B873F" : "#3E3E3E", color: "#fff", border: "none", padding: "8px 14px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
          >
            {isOpen ? "Loja ABERTA" : "Loja FECHADA"}
          </button>
          <button
            onClick={() => setTab(tab === "orders" ? "menu" : "orders")}
            style={{ background: "rgba(255,255,255,0.2)", color: "#fff", border: "1px solid rgba(255,255,255,0.4)", padding: "8px 14px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
          >
            {tab === "orders" ? "Gerenciar Cardápio" : "Voltar para Pedidos"}
          </button>
        </div>
      </header>

      {tab === "orders" ? (
        <div style={{ display: "grid", gridTemplateColumns: "320px 1fr", gap: 20, padding: 20, flex: 1 }}>
          {/* Lista de pedidos */}
          <aside style={{ background: "#fff", borderRadius: 14, padding: 16, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 12 }}>
              <strong>Pedidos ({orders.length})</strong>
              <button
                onClick={simulateNewOrder}
                style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "6px 10px", borderRadius: 8, fontSize: 12, fontWeight: 700, cursor: "pointer" }}
              >
                + Simular pedido
              </button>
            </div>
            <div style={{ display: "grid", gap: 10 }}>
              {orders.map((order) => (
                <div
                  key={order.id}
                  onClick={() => setSelectedId(order.id)}
                  style={{
                    padding: 12,
                    borderRadius: 12,
                    cursor: "pointer",
                    border: selected?.id === order.id ? "2px solid #EA1D2C" : "1px solid #EAEAEA",
                    background: order.kitchenStatus === "pending" ? "#FFF5F5" : "#fff"
                  }}
                >
                  <div style={{ display: "flex", justifyContent: "space-between" }}>
                    <strong>{order.id}</strong>
                    <span style={{ fontSize: 12, fontWeight: 700, color: "#EA1D2C" }}>{STATUS_LABEL[order.kitchenStatus]}</span>
                  </div>
                  <div style={{ fontSize: 13, marginTop: 4 }}>{order.customerName}</div>
                  <div style={{ fontSize: 12, color: "#717171", marginTop: 2 }}>
                    R$ {order.total.toFixed(2).replace(".", ",")} • {order.createdAt}
                  </div>
                </div>
              ))}
            </div>
          </aside>

          {/* Detalhes do pedido */}
          <main style={{ background: "#fff", borderRadius: 14, padding: 24, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
            {selected ? (
              <div style={{ display: "grid", gap: 16 }}>
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                  <div>
                    <h2 style={{ fontSize: 22 }}>Pedido {selected.id}</h2>
                    <div style={{ color: "#717171", fontSize: 14 }}>{selected.customerName} • {selected.payment}</div>
                  </div>
                  <span style={{ background: "#FFF0F1", color: "#EA1D2C", padding: "6px 12px", borderRadius: 999, fontWeight: 700, fontSize: 13 }}>
                    {STATUS_LABEL[selected.kitchenStatus]}
                  </span>
                </div>

                <div style={{ background: "#F7F7F7", padding: 12, borderRadius: 10, fontSize: 14 }}>
                  <strong>Entrega:</strong> {selected.address}
                  <div style={{ marginTop: 4, fontSize: 12, color: "#717171" }}>
                    Modalidade: {selected.deliveryMode === "own_courier" ? "Entregador próprio do restaurante" : "Despacho automático TôComFome"}
                  </div>
                </div>

                <div>
                  <strong style={{ display: "block", marginBottom: 8 }}>Itens do pedido</strong>
                  {selected.items.map((it, i) => (
                    <div key={i} style={{ display: "flex", justifyContent: "space-between", padding: "8px 0", borderBottom: "1px solid #F0F0F0" }}>
                      <div>
                        <strong>{it.qty}x {it.name}</strong>
                        {it.notes && <div style={{ fontSize: 12, color: "#EA1D2C" }}>Obs: {it.notes}</div>}
                      </div>
                      <span>R$ {(it.qty * it.price).toFixed(2).replace(".", ",")}</span>
                    </div>
                  ))}
                  <div style={{ display: "flex", justifyContent: "space-between", marginTop: 12, fontWeight: 800, fontSize: 18 }}>
                    <span>Total</span>
                    <span style={{ color: "#EA1D2C" }}>R$ {selected.total.toFixed(2).replace(".", ",")}</span>
                  </div>
                </div>

                {selected.kitchenStatus === "pending" && (
                  <div style={{ display: "grid", gap: 10, paddingTop: 8 }}>
                    <div style={{ display: "flex", gap: 8, alignItems: "center" }}>
                      <span style={{ fontSize: 14 }}>Tempo de preparo:</span>
                      {[15, 25, 35, 45].map((min) => (
                        <button
                          key={min}
                          onClick={() => setPrepMinutes(min)}
                          style={{
                            padding: "6px 12px",
                            borderRadius: 8,
                            border: prepMinutes === min ? "2px solid #EA1D2C" : "1px solid #DDD",
                            background: prepMinutes === min ? "#FFF0F1" : "#fff",
                            fontWeight: 700,
                            cursor: "pointer"
                          }}
                        >
                          {min} min
                        </button>
                      ))}
                    </div>
                    <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
                      <button
                        onClick={() => updateOrder(selected.id, { kitchenStatus: "accepted", prepMinutes, deliveryMode: "auto_dispatch" })}
                        style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "12px 18px", borderRadius: 10, fontWeight: 800, cursor: "pointer" }}
                      >
                        Aceitar e Acionar Entregador Automático
                      </button>
                      <button
                        onClick={() => updateOrder(selected.id, { kitchenStatus: "accepted", prepMinutes, deliveryMode: "own_courier" })}
                        style={{ background: "#3E3E3E", color: "#fff", border: "none", padding: "12px 18px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
                      >
                        Aceitar com Entregador Próprio
                      </button>
                      <button
                        onClick={() => updateOrder(selected.id, { kitchenStatus: "rejected" })}
                        style={{ background: "#fff", color: "#EA1D2C", border: "1px solid #EA1D2C", padding: "12px 18px", borderRadius: 10, fontWeight: 700, cursor: "pointer" }}
                      >
                        Recusar
                      </button>
                    </div>
                  </div>
                )}

                {selected.kitchenStatus === "accepted" && (
                  <button
                    onClick={() => updateOrder(selected.id, { kitchenStatus: "preparing" })}
                    style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "12px 18px", borderRadius: 10, fontWeight: 800, cursor: "pointer", width: "fit-content" }}
                  >
                    Iniciar Preparo
                  </button>
                )}

                {selected.kitchenStatus === "preparing" && (
                  <button
                    onClick={() => updateOrder(selected.id, { kitchenStatus: "ready" })}
                    style={{ background: "#1B873F", color: "#fff", border: "none", padding: "12px 18px", borderRadius: 10, fontWeight: 800, cursor: "pointer", width: "fit-content" }}
                  >
                    Marcar como Pronto para Retirada
                  </button>
                )}
              </div>
            ) : (
              <p>Nenhum pedido selecionado.</p>
            )}
          </main>
        </div>
      ) : (
        <main style={{ maxWidth: 800, width: "100%", margin: "24px auto", background: "#fff", borderRadius: 14, padding: 24, boxShadow: "0 2px 12px rgba(0,0,0,0.05)" }}>
          <h2 style={{ marginBottom: 16 }}>Cardápio da Loja</h2>
          <div style={{ display: "flex", gap: 8, marginBottom: 20 }}>
            <input
              value={newItemName}
              onChange={(e) => setNewItemName(e.target.value)}
              placeholder="Nome do item"
              style={{ flex: 1, padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
            />
            <input
              value={newItemPrice}
              onChange={(e) => setNewItemPrice(e.target.value)}
              placeholder="Preço (ex: 29,90)"
              style={{ width: 150, padding: 10, borderRadius: 8, border: "1px solid #DDD" }}
            />
            <button
              onClick={addMenuItem}
              style={{ background: "#EA1D2C", color: "#fff", border: "none", padding: "10px 16px", borderRadius: 8, fontWeight: 700, cursor: "pointer" }}
            >
              Adicionar
            </button>
          </div>
          <div style={{ display: "grid", gap: 10 }}>
            {menu.map((item) => (
              <div key={item.id} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", padding: 12, border: "1px solid #EAEAEA", borderRadius: 10 }}>
                <div>
                  <strong>{item.name}</strong>
                  <div style={{ fontSize: 13, color: "#717171" }}>{item.category} • R$ {item.price.toFixed(2).replace(".", ",")}</div>
                </div>
                <button
                  onClick={() => setMenu((prev) => prev.map((m) => (m.id === item.id ? { ...m, available: !m.available } : m)))}
                  style={{
                    background: item.available ? "#1B873F" : "#717171",
                    color: "#fff",
                    border: "none",
                    padding: "6px 12px",
                    borderRadius: 8,
                    fontWeight: 700,
                    cursor: "pointer"
                  }}
                >
                  {item.available ? "Disponível" : "Pausado"}
                </button>
              </div>
            ))}
          </div>
        </main>
      )}
    </div>
  );
}
