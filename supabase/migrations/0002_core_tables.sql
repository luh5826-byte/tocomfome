-- 0002_core_tables.sql
-- Tabelas principais do TôComFome (Reserva - PR).

CREATE TABLE public.profiles (
  id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  role public.user_role NOT NULL DEFAULT 'customer',
  full_name text NOT NULL DEFAULT '',
  phone text,
  avatar_url text,
  fcm_token text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.addresses (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  label text NOT NULL DEFAULT 'Casa',
  street text NOT NULL,
  number text NOT NULL,
  complement text,
  neighborhood text NOT NULL,
  city text NOT NULL DEFAULT 'Reserva',
  state text NOT NULL DEFAULT 'PR',
  location geography(Point, 4326) NOT NULL,
  is_default boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.restaurants (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  name text NOT NULL,
  description text,
  category text NOT NULL DEFAULT 'Lanches',
  phone text,
  address_text text NOT NULL,
  location geography(Point, 4326) NOT NULL,
  logo_url text,
  cover_url text,
  opening_hours jsonb NOT NULL DEFAULT '{}'::jsonb,
  is_open boolean NOT NULL DEFAULT false,
  avg_prep_minutes integer NOT NULL DEFAULT 30,
  rating_avg numeric(3,2) NOT NULL DEFAULT 5.00,
  is_approved boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_restaurants_location ON public.restaurants USING GIST (location);

CREATE TABLE public.menu_categories (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  restaurant_id uuid NOT NULL REFERENCES public.restaurants(id) ON DELETE CASCADE,
  name text NOT NULL,
  sort_order integer NOT NULL DEFAULT 0,
  is_active boolean NOT NULL DEFAULT true
);

CREATE TABLE public.menu_items (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  restaurant_id uuid NOT NULL REFERENCES public.restaurants(id) ON DELETE CASCADE,
  category_id uuid NOT NULL REFERENCES public.menu_categories(id) ON DELETE CASCADE,
  name text NOT NULL,
  description text,
  price numeric(10,2) NOT NULL CHECK (price >= 0),
  image_url text,
  is_available boolean NOT NULL DEFAULT true,
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.item_options (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  menu_item_id uuid NOT NULL REFERENCES public.menu_items(id) ON DELETE CASCADE,
  group_name text NOT NULL,
  name text NOT NULL,
  price_delta numeric(10,2) NOT NULL DEFAULT 0 CHECK (price_delta >= 0),
  is_required boolean NOT NULL DEFAULT false,
  max_select integer NOT NULL DEFAULT 1,
  is_available boolean NOT NULL DEFAULT true
);

CREATE TABLE public.couriers (
  id uuid PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
  vehicle_type text NOT NULL DEFAULT 'moto',
  vehicle_plate text NOT NULL,
  cnh_url text,
  selfie_url text,
  is_approved boolean NOT NULL DEFAULT false,
  is_online boolean NOT NULL DEFAULT false,
  rating_avg numeric(3,2) NOT NULL DEFAULT 5.00,
  last_order_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

-- Posição atual de cada entregador (1 linha por entregador, atualizada via UPSERT)
CREATE TABLE public.courier_locations (
  courier_id uuid PRIMARY KEY REFERENCES public.couriers(id) ON DELETE CASCADE,
  location geography(Point, 4326) NOT NULL,
  heading real,
  speed real,
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_courier_locations_geo ON public.courier_locations USING GIST (location);

CREATE TABLE public.orders (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  customer_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  restaurant_id uuid NOT NULL REFERENCES public.restaurants(id) ON DELETE RESTRICT,
  courier_id uuid REFERENCES public.couriers(id) ON DELETE SET NULL,
  delivery_address_snapshot jsonb NOT NULL,
  delivery_location geography(Point, 4326) NOT NULL,
  status public.order_status NOT NULL DEFAULT 'awaiting_payment',
  kitchen_status public.kitchen_status NOT NULL DEFAULT 'pending',
  delivery_status public.delivery_status NOT NULL DEFAULT 'unassigned',
  payment_method public.payment_method NOT NULL DEFAULT 'pix',
  subtotal numeric(10,2) NOT NULL CHECK (subtotal >= 0),
  delivery_fee numeric(10,2) NOT NULL CHECK (delivery_fee >= 0),
  courier_payout numeric(10,2) NOT NULL DEFAULT 6.00 CHECK (courier_payout >= 0),
  total numeric(10,2) NOT NULL CHECK (total >= 0),
  prep_minutes_estimated integer,
  cancel_reason text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.order_items (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL REFERENCES public.orders(id) ON DELETE CASCADE,
  menu_item_id uuid REFERENCES public.menu_items(id) ON DELETE SET NULL,
  item_name text NOT NULL,
  quantity integer NOT NULL CHECK (quantity > 0),
  unit_price numeric(10,2) NOT NULL CHECK (unit_price >= 0),
  selected_options jsonb NOT NULL DEFAULT '[]'::jsonb,
  notes text
);

CREATE TABLE public.order_status_history (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL REFERENCES public.orders(id) ON DELETE CASCADE,
  changed_by uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
  field_changed text NOT NULL,
  old_value text,
  new_value text NOT NULL,
  reason text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.dispatch_offers (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL REFERENCES public.orders(id) ON DELETE CASCADE,
  courier_id uuid NOT NULL REFERENCES public.couriers(id) ON DELETE CASCADE,
  status public.offer_status NOT NULL DEFAULT 'pending',
  distance_km numeric(6,2),
  score numeric(8,4),
  created_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz NOT NULL,
  responded_at timestamptz
);

-- Garante no banco que só exista 1 oferta ativa ('pending') por pedido de cada vez
CREATE UNIQUE INDEX idx_one_pending_offer_per_order
  ON public.dispatch_offers (order_id)
  WHERE status = 'pending';

CREATE TABLE public.payments (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL REFERENCES public.orders(id) ON DELETE RESTRICT,
  provider text NOT NULL DEFAULT 'mercadopago',
  external_id text UNIQUE,
  method public.payment_method NOT NULL,
  status public.payment_status NOT NULL DEFAULT 'pending',
  amount numeric(10,2) NOT NULL CHECK (amount >= 0),
  pix_qr_code text,
  pix_copy_paste text,
  raw_payload jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.ledger_entries (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL REFERENCES public.orders(id) ON DELETE RESTRICT,
  party public.ledger_party NOT NULL,
  party_id uuid,
  amount numeric(10,2) NOT NULL,
  is_settled boolean NOT NULL DEFAULT false,
  settled_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE public.reviews (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id uuid NOT NULL UNIQUE REFERENCES public.orders(id) ON DELETE CASCADE,
  customer_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  restaurant_rating integer CHECK (restaurant_rating BETWEEN 1 AND 5),
  courier_rating integer CHECK (courier_rating BETWEEN 1 AND 5),
  comment text,
  created_at timestamptz NOT NULL DEFAULT now()
);

-- Configurações globais da plataforma (editáveis no painel Admin)
CREATE TABLE public.settings (
  id integer PRIMARY KEY DEFAULT 1 CHECK (id = 1),
  dispatch_radius_km numeric(5,2) NOT NULL DEFAULT 5.00,
  dispatch_fallback_radius_km numeric(5,2) NOT NULL DEFAULT 8.00,
  offer_timeout_seconds integer NOT NULL DEFAULT 30,
  restaurant_accept_timeout_minutes integer NOT NULL DEFAULT 3,
  max_active_orders_per_courier integer NOT NULL DEFAULT 2,
  platform_commission_percent numeric(5,2) NOT NULL DEFAULT 10.00,
  delivery_base_fee numeric(10,2) NOT NULL DEFAULT 6.00,
  delivery_per_km_fee numeric(10,2) NOT NULL DEFAULT 1.50,
  courier_min_payout numeric(10,2) NOT NULL DEFAULT 6.00,
  courier_per_km_payout numeric(10,2) NOT NULL DEFAULT 1.00,
  weight_distance numeric(4,2) NOT NULL DEFAULT 0.60,
  weight_rating numeric(4,2) NOT NULL DEFAULT 0.25,
  weight_idle numeric(4,2) NOT NULL DEFAULT 0.15,
  updated_at timestamptz NOT NULL DEFAULT now()
);

-- Insere configuração padrão para Reserva - PR (mínimo R$ 6,00 por entrega para o entregador)
INSERT INTO public.settings (id) VALUES (1) ON CONFLICT (id) DO NOTHING;

-- Cria automaticamente um perfil em public.profiles quando um usuário se cadastra no Supabase Auth
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  INSERT INTO public.profiles (id, role, full_name, phone)
  VALUES (
    NEW.id,
    COALESCE((NEW.raw_user_meta_data->>'role')::public.user_role, 'customer'),
    COALESCE(NEW.raw_user_meta_data->>'full_name', ''),
    NEW.raw_user_meta_data->>'phone'
  );
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();
