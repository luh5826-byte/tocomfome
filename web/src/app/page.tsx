import Link from "next/link";

export default function HomePage() {
  return (
    <main style={{ minHeight: "100vh", display: "grid", placeItems: "center", padding: 24 }}>
      <div style={{ background: "#fff", padding: 32, borderRadius: 16, maxWidth: 440, width: "100%", boxShadow: "0 6px 24px rgba(0,0,0,0.06)", textAlign: "center" }}>
        <h1 style={{ color: "#EA1D2C", fontSize: 32, fontWeight: 800 }}>TôComFome</h1>
        <p style={{ color: "#717171", marginTop: 6, marginBottom: 24 }}>Reserva - PR • Painéis Web</p>
        <div style={{ display: "grid", gap: 12 }}>
          <Link href="/restaurante" style={{ background: "#EA1D2C", color: "#fff", padding: "14px 16px", borderRadius: 12, textDecoration: "none", fontWeight: 700 }}>
            Acessar Painel do Restaurante
          </Link>
          <Link href="/admin" style={{ border: "1px solid #EA1D2C", color: "#EA1D2C", padding: "14px 16px", borderRadius: 12, textDecoration: "none", fontWeight: 700 }}>
            Acessar Painel Admin
          </Link>
        </div>
      </div>
    </main>
  );
}
