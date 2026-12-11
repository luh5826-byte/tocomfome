-- 0001_extensions_and_enums.sql
-- Extensões necessárias para geolocalização (PostGIS) e UUIDs.

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Papéis de usuário na plataforma
CREATE TYPE public.user_role AS ENUM (
  'customer',
  'restaurant',
  'courier',
  'admin'
);

-- Estado macro do pedido
CREATE TYPE public.order_status AS ENUM (
  'awaiting_payment',
  'paid',
  'active',
  'completed',
  'cancelled'
);

-- Estado independente da cozinha (evita sobrescrever status do entregador)
CREATE TYPE public.kitchen_status AS ENUM (
  'pending',
  'accepted',
  'preparing',
  'ready',
  'rejected'
);

-- Estado independente da entrega
CREATE TYPE public.delivery_status AS ENUM (
  'unassigned',
  'searching',
  'courier_assigned',
  'arrived_at_restaurant',
  'picked_up',
  'delivered',
  'failed_dispatch',
  'own_courier'
);

-- Estado de cada oferta de despacho automático
CREATE TYPE public.offer_status AS ENUM (
  'pending',
  'accepted',
  'declined',
  'expired',
  'cancelled'
);

-- Pagamentos
CREATE TYPE public.payment_method AS ENUM (
  'pix',
  'card'
);

CREATE TYPE public.payment_status AS ENUM (
  'pending',
  'approved',
  'rejected',
  'refunded',
  'cancelled'
);

-- Partes financeiras no livro-razão (ledger)
CREATE TYPE public.ledger_party AS ENUM (
  'restaurant',
  'courier',
  'platform'
);
