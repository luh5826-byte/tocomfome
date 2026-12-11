import { NextResponse } from "next/server";
import { getPendingOffer, respondOffer } from "@/lib/store";

export async function GET() {
  return NextResponse.json({ offer: getPendingOffer() });
}

export async function POST(req: Request) {
  const { offerId, action, courierName } = await req.json();
  if (!offerId || (action !== "accept" && action !== "decline")) {
    return NextResponse.json({ error: "offerId e action (accept/decline) obrigatórios" }, { status: 400 });
  }
  const offer = respondOffer(offerId, action, courierName);
  if (!offer) {
    return NextResponse.json({ error: "Oferta expirada ou indisponível" }, { status: 409 });
  }
  return NextResponse.json({ ok: true, offer });
}
