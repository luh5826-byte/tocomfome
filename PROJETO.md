# TôComFome — Especificação Oficial do Projeto

## 1. Contexto
Plataforma de delivery de comida para **Reserva - PR** (Brasil).
- **Diferencial**: despacho automático de entregadores quando o restaurante aceita o pedido (com fallback por raio e opção de entregador próprio no restaurante).
- **Identidade visual**: padrão moderno estilo iFood/Rappi, cor primária `#EA1D2C` (vermelho iFood), fundo claro `#FFFFFF` / `#F7F7F7`, texto `#3E3E3E`.

## 2. Regras de Trabalho
- Trabalhar um módulo por vez, na ordem das fases (Fase 0 a Fase 6), aguardando aprovação entre fases.
- Código e nomes de variáveis em inglês; textos das telas em Português do Brasil (PT-BR).
- Alterações no banco somente por migrations SQL versionadas (`supabase/migrations/`).
- Nunca colocar chaves ou senhas no código. Usar `.env` fora do Git. `SUPABASE_SERVICE_ROLE_KEY` fica apenas no servidor/worker.
- Sempre compilar `.apk` Android nativo diretamente (Kotlin + Jetpack Compose). **Nunca usar Expo.**

## 3. Stack
- **App do Cliente e App do Entregador**: Android Nativo (**Kotlin + Jetpack Compose**), projeto multi-módulo (`android/:core`, `android/:app-cliente`, `android/:app-entregador`) gerando dois `.apk` distintos.
- **Painel do Restaurante e Painel Admin**: **Next.js** (App Router, TypeScript, Tailwind CSS) em `web/` com rotas `/restaurante` e `/admin`.
- **Backend**: **Supabase** (Postgres + PostGIS, Auth, Realtime, Storage, Edge Functions).
- **Worker de Despacho**: serviço leve Node.js/TypeScript (`worker/`) para expiração exata de ofertas de 30 segundos.
- **Mapas e Rotas**: **OpenStreetMap (OSM) + Mapbox** (mesma stack do RodoCam).
- **Pagamentos**: **Mercado Pago** (Pix e Cartão online; sem dinheiro na entrega no MVP).
- **Notificações Push**: Firebase Cloud Messaging (FCM).

## 4. Perfis e Telas
- **Cliente (APK)**: Login (Google + E-mail/Senha), Home com restaurantes/categorias/busca, página do restaurante com cardápio/adicionais, carrinho + endereço com pino no mapa + pagamento, acompanhamento ao vivo no mapa, histórico e avaliações.
- **Restaurante (Web `/restaurante`)**: Login, abrir/fechar loja e horários, pedidos em tempo real com alerta sonoro (aceitar com tempo de preparo, recusar com motivo, marcar como pronto), gestão de cardápio, relatório diário/semanal, opção de entregador próprio por pedido.
- **Entregador (APK)**: Cadastro com documentos (CNH, foto, placa) aguardando aprovação do admin, botão online/offline com GPS em primeiro plano (`ForegroundService`), tela de oferta de 30s com alerta sonoro, navegação externa (Google Maps/Waze) e botões de status, ganhos do dia/semana.
- **Admin (Web `/admin`)**: Aprovar restaurantes e entregadores, mapa ao vivo de pedidos e entregadores, atribuição manual de entregador, configurar taxas/comissão/raio/pesos, cancelar e reembolsar pedidos.

## 5. Máquina de Estados do Pedido (Corrigida)
Para evitar conflito entre preparo na cozinha e aceite do entregador, `orders` mantém 3 colunas de estado:
- `status` (macro): `awaiting_payment`, `paid`, `active`, `completed`, `cancelled`
- `kitchen_status`: `pending`, `accepted`, `preparing`, `ready`, `rejected`
- `delivery_status`: `unassigned`, `searching`, `courier_assigned`, `arrived_at_restaurant`, `picked_up`, `delivered`, `failed_dispatch`, `own_courier`

Toda mudança de status é registrada em `order_status_history` com timestamp e autor.

## 6. Despacho Automático
- Disparado ao restaurante aceitar o pedido (`kitchen_status = accepted` e `delivery_status != own_courier`).
- Elegibilidade: aprovado, online, última localização `< 60s`, dentro de `5 km` (fallback `8 km`), `< 2` entregas ativas, ainda não ofertado para o pedido.
- Ranking ponderado configurável em `settings`: distância (maior peso), nota média e tempo ocioso.
- Oferta de **30 segundos** (`dispatch_offers`, índice único parcial garantindo 1 oferta `pending` por pedido).
- Aceite atômico via função SQL (`accept_dispatch_offer`).
- Expiração controlada pelo `worker/` a cada 5 segundos.

## 7. Pagamentos e Taxas (Reserva - PR)
- Pix (QR Code + copia e cola) e Cartão via **Mercado Pago** (confirmação exclusivamente via webhook validado e idempotente).
- **Repasse mínimo do entregador**: **R$ 6,00 por entrega** (`courier_min_payout = 6.00`), mais adicional por km configurável em `settings`.
- Repasses registrados em `ledger_entries` para fechamento semanal/quinzenal no MVP.

## 8. Segurança e LGPD
- RLS ativado em todas as tabelas.
- Operações sensíveis somente no servidor (Edge Functions / Worker com `service_role`).
- Localização do entregador coletada somente enquanto online ou em corrida, com retenção de histórico de 30 dias.

## 9. Fases de Desenvolvimento
- **Fase 0**: Base do projeto, migrations iniciais, RLS, login e papéis (Android + Web).
- **Fase 1**: Pedido básico (cliente -> restaurante) com pagamento simulado.
- **Fase 2**: App do entregador + GPS em background (`ForegroundService`) testado em celular real.
- **Fase 3**: Motor de despacho automático + tela de oferta 30s + atribuição manual + log.
- **Fase 4**: Acompanhamento em tempo real no mapa (OSM/Mapbox) + push FCM.
- **Fase 5**: Pagamentos reais (Mercado Pago Pix/Cartão), webhooks, reembolso e `ledger_entries`.
- **Fase 6**: Avaliações, relatórios, LGPD, testes de RLS e publicação.
