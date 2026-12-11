import { NextResponse } from "next/server";
import { createOrder, getOrders, updateOrder } from "@/lib/store";

export async function GET() {
  return NextResponse.json({ orders: getOrders() });
}

export async function POST(req: Request) {
  const body = await req.json();
  const order = createOrder(body);
  return NextResponse.json({ order }, { status: 201 });
}

export async function PATCH(req: Request) {
  const body = await req.json();
  const { id, ...patch } = body;
  if (!id) {
    return NextResponse.json({ error: "id obrigatório" }, { status: 400 });
  }
  const order = updateOrder(id, patch);
  if (!order) {
    return NextResponse.json({ error: "Pedido não encontrado" }, { status: 404 });
  }
  return NextResponse.json({ order });
}
