export default function PrivacyPolicyPage() {
  return (
    <main style={{ maxWidth: 760, margin: "32px auto", padding: 24, background: "#fff", borderRadius: 16 }}>
      <h1 style={{ color: "#EA1D2C", marginBottom: 12 }}>Política de Privacidade — TôComFome (LGPD)</h1>
      <p style={{ lineHeight: 1.6, marginBottom: 12 }}>
        O TôComFome coleta apenas os dados necessários para processar pedidos de delivery em Reserva - PR: nome, e-mail, telefone/WhatsApp e endereço de entrega.
      </p>
      <p style={{ lineHeight: 1.6, marginBottom: 12 }}>
        <strong>Localização de entregadores:</strong> coletada exclusivamente enquanto o entregador estiver com o status Online ou em corrida ativa, sendo descartada automaticamente após 30 dias.
      </p>
      <p style={{ lineHeight: 1.6 }}>
        <strong>Exclusão de conta:</strong> o usuário pode solicitar a exclusão de seus dados pessoais a qualquer momento pelo app ou suporte, respeitando apenas a guarda legal de registros fiscais.
      </p>
    </main>
  );
}
