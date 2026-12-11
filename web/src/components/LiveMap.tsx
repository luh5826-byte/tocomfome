"use client";

/**
 * Mapa ao vivo de Reserva - PR usando Mapbox Static/Streets (mesma chave do RodoCam)
 * com fallback automático para OpenStreetMap caso o token não esteja definido.
 */
export function LiveMap() {
  const lat = -24.6503;
  const lng = -50.8506;
  const token = process.env.NEXT_PUBLIC_MAPBOX_TOKEN;

  const mapboxImgUrl = token
    ? `https://api.mapbox.com/styles/v1/mapbox/streets-v12/static/pin-l-restaurant+EA1D2C(${lng},${lat}),pin-s-scooter+1B873F(${lng + 0.004},${lat + 0.003})/${lng},${lat},14,0/900x360@2x?access_token=${token}`
    : null;

  const bbox = `${lng - 0.03},${lat - 0.02},${lng + 0.03},${lat + 0.02}`;
  const osmUrl = `https://www.openstreetmap.org/export/embed.html?bbox=${bbox}&layer=mapnik&marker=${lat},${lng}`;

  return (
    <div style={{ borderRadius: 14, overflow: "hidden", border: "1px solid #EAEAEA", background: "#fff" }}>
      <div style={{ padding: "10px 14px", display: "flex", justifyContent: "space-between", alignItems: "center", borderBottom: "1px solid #F0F0F0" }}>
        <strong>Mapa ao Vivo — Reserva, PR ({token ? "Mapbox Streets" : "OpenStreetMap"})</strong>
        <span style={{ fontSize: 12, color: "#1B873F", fontWeight: 700 }}>• Modo Teste Local</span>
      </div>
      {mapboxImgUrl ? (
        <img
          src={mapboxImgUrl}
          alt="Mapa Mapbox de Reserva - PR com restaurante e entregador"
          style={{ width: "100%", height: 320, objectFit: "cover", display: "block" }}
        />
      ) : (
        <iframe
          title="Mapa Reserva PR"
          src={osmUrl}
          style={{ width: "100%", height: 320, border: "none", display: "block" }}
          loading="lazy"
        />
      )}
    </div>
  );
}
