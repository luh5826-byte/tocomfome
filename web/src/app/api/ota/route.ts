import { NextResponse } from "next/server";

// Manifesto OTA dos 2 APKs Android (Cliente e Entregador)
export async function GET() {
  return NextResponse.json({
    cliente: {
      versionCode: 1,
      versionName: "0.1.0",
      apkUrl: "https://github.com/luh5826-byte/tocomfome/releases/latest/download/tocomfome-cliente.apk",
      notes: "Versão inicial TôComFome Cliente conectada ao painel."
    },
    entregador: {
      versionCode: 1,
      versionName: "0.1.0",
      apkUrl: "https://github.com/luh5826-byte/tocomfome/releases/latest/download/tocomfome-entregador.apk",
      notes: "Versão inicial TôComFome Entregador com oferta de 30s e GPS em 1º plano."
    }
  });
}
