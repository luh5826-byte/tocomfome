import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "TôComFome — Painel",
  description: "Plataforma de delivery com despacho automático em Reserva - PR"
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR">
      <body>{children}</body>
    </html>
  );
}
