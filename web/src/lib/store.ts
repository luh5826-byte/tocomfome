// Store em memória no servidor Next.js (Render) para testes integrados sem Supabase.
// Permite fluxo real: App Cliente APK -> Painel Restaurante -> Despacho Automático -> App Entregador APK -> Admin.

export type KitchenStatus = "pending" | "accepted" | "preparing" | "ready" | "rejected";
export type DeliveryStatus =
  | "unassigned"
  | "searching"
  | "courier_assigned"
  | "arrived_at_restaurant"
  | "picked_up"
  | "delivered"
  | "failed_dispatch"
  | "own_courier";

export interface OrderItem {
  name: string;
  qty: number;
  price: number;
  notes?: string;
}

export interface LiveOrder {
  id: string;
  restaurantName: string;
  customerName: string;
  address: string;
  payment: string;
  items: OrderItem[];
  subtotal: number;
  deliveryFee: number;
  courierPayout: number;
  total: number;
  kitchenStatus: KitchenStatus;
  deliveryStatus: DeliveryStatus;
  prepMinutes?: number;
  courierName?: string;
  createdAt: string;
}

export interface DispatchOffer {
  id: string;
  orderId: string;
  restaurantName: string;
  restaurantAddress: string;
  customerAddress: string;
  distanceKm: number;
  payoutBrl: number;
  status: "pending" | "accepted" | "declined" | "expired";
  expiresAt: number;
}

const g = globalThis as unknown as {
  __tcfOrders?: LiveOrder[];
  __tcfOffers?: DispatchOffer[];
};

if (!g.__tcfOrders) {
  g.__tcfOrders = [
    {
      id: "TCF-4821",
      restaurantName: "Reserva Burger & Grill",
      customerName: "João Silva",
      address: "Av. Coronel Rogério Borba, 210 - Centro, Reserva - PR",
      payment: "Pix (Teste)",
      items: [
        { name: "X-Reserva Artesanal", qty: 2, price: 28.9, notes: "1 sem cebola" },
        { name: "Coca-Cola Lata 350ml", qty: 2, price: 6.0 }
      ],
      subtotal: 69.8,
      deliveryFee: 6.0,
      courierPayout: 6.0,
      total: 75.8,
      kitchenStatus: "pending",
      deliveryStatus: "unassigned",
      createdAt: new Date().toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })
    }
  ];
}

if (!g.__tcfOffers) {
  g.__tcfOffers = [];
}

export function getOrders(): LiveOrder[] {
  return g.__tcfOrders!;
}

export function createOrder(input: Partial<LiveOrder>): LiveOrder {
  const id = `TCF-${Math.floor(1000 + Math.random() * 9000)}`;
  const subtotal = Number(input.subtotal ?? 0);
  const deliveryFee = Math.max(Number(input.deliveryFee ?? 6.0), 6.0);
  const order: LiveOrder = {
    id,
    restaurantName: input.restaurantName || "Reserva Burger & Grill",
    customerName: input.customerName || "Cliente App",
    address: input.address || "Centro, Reserva - PR",
    payment: input.payment || "Pix (Teste)",
    items: input.items || [],
    subtotal,
    deliveryFee,
    courierPayout: 6.0,
    total: Number((subtotal + deliveryFee).toFixed(2)),
    kitchenStatus: "pending",
    deliveryStatus: "unassigned",
    createdAt: new Date().toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })
  };
  g.__tcfOrders!.unshift(order);
  return order;
}

export function updateOrder(id: string, patch: Partial<LiveOrder>): LiveOrder | null {
  const idx = g.__tcfOrders!.findIndex((o) => o.id === id);
  if (idx === -1) return null;
  const updated = { ...g.__tcfOrders![idx], ...patch };
  g.__tcfOrders![idx] = updated;

  // Ao restaurante aceitar com despacho automático, cria oferta de 30s para o App do Entregador
  if (patch.kitchenStatus === "accepted" && updated.deliveryStatus !== "own_courier") {
    updated.deliveryStatus = "searching";
    g.__tcfOrders![idx] = updated;
    const alreadyExists = g.__tcfOffers!.some((of) => of.orderId === id && of.status === "pending");
    if (!alreadyExists) {
      g.__tcfOffers!.unshift({
        id: `OFF-${Math.floor(1000 + Math.random() * 9000)}`,
        orderId: updated.id,
        restaurantName: updated.restaurantName,
        restaurantAddress: "Av. Coronel Rogério Borba, 412 - Centro, Reserva - PR",
        customerAddress: updated.address,
        distanceKm: 1.8,
        payoutBrl: Math.max(updated.courierPayout, 6.0),
        status: "pending",
        expiresAt: Date.now() + 30_000
      });
    }
  }
  return updated;
}

export function getPendingOffer(): DispatchOffer | null {
  const now = Date.now();
  for (const offer of g.__tcfOffers!) {
    if (offer.status === "pending" && offer.expiresAt <= now) {
      offer.status = "expired";
    }
  }
  return g.__tcfOffers!.find((o) => o.status === "pending") ?? null;
}

export function respondOffer(offerId: string, action: "accept" | "decline", courierName = "Entregador App"): DispatchOffer | null {
  const offer = g.__tcfOffers!.find((o) => o.id === offerId);
  if (!offer || offer.status !== "pending") return null;
  offer.status = action === "accept" ? "accepted" : "declined";
  if (action === "accept") {
    updateOrder(offer.orderId, { deliveryStatus: "courier_assigned", courierName });
  }
  return offer;
}
