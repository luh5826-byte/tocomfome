-- 0003_rls_policies.sql
-- Row Level Security (RLS) obrigatório em todas as tabelas.

CREATE OR REPLACE FUNCTION public.current_user_role()
RETURNS public.user_role
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT role FROM public.profiles WHERE id = auth.uid();
$$;

-- Habilitar RLS em todas as tabelas
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.addresses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.restaurants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.menu_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.menu_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.item_options ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.couriers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.courier_locations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.order_status_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.dispatch_offers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ledger_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reviews ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.settings ENABLE ROW LEVEL SECURITY;

-- PROFILES: usuário vê e edita o próprio perfil (sem mudar role); admin vê tudo
CREATE POLICY "profiles_select_own_or_admin" ON public.profiles
  FOR SELECT USING (id = auth.uid() OR public.current_user_role() = 'admin');

CREATE POLICY "profiles_update_own" ON public.profiles
  FOR UPDATE USING (id = auth.uid())
  WITH CHECK (id = auth.uid() AND role = (SELECT role FROM public.profiles WHERE id = auth.uid()));

-- ADDRESSES: cliente gerencia apenas os próprios endereços
CREATE POLICY "addresses_own" ON public.addresses
  FOR ALL USING (user_id = auth.uid() OR public.current_user_role() = 'admin')
  WITH CHECK (user_id = auth.uid() OR public.current_user_role() = 'admin');

-- RESTAURANTS: aprovados são visíveis publicamente; dono gerencia sua loja; admin tudo
CREATE POLICY "restaurants_public_read" ON public.restaurants
  FOR SELECT USING (is_approved = true OR owner_id = auth.uid() OR public.current_user_role() = 'admin');

CREATE POLICY "restaurants_owner_write" ON public.restaurants
  FOR ALL USING (owner_id = auth.uid() OR public.current_user_role() = 'admin')
  WITH CHECK (owner_id = auth.uid() OR public.current_user_role() = 'admin');

-- MENU: leitura pública de lojas aprovadas; escrita somente dono ou admin
CREATE POLICY "menu_categories_read" ON public.menu_categories FOR SELECT USING (true);
CREATE POLICY "menu_categories_write" ON public.menu_categories
  FOR ALL USING (
    EXISTS (SELECT 1 FROM public.restaurants r WHERE r.id = restaurant_id AND r.owner_id = auth.uid())
    OR public.current_user_role() = 'admin'
  );

CREATE POLICY "menu_items_read" ON public.menu_items FOR SELECT USING (true);
CREATE POLICY "menu_items_write" ON public.menu_items
  FOR ALL USING (
    EXISTS (SELECT 1 FROM public.restaurants r WHERE r.id = restaurant_id AND r.owner_id = auth.uid())
    OR public.current_user_role() = 'admin'
  );

CREATE POLICY "item_options_read" ON public.item_options FOR SELECT USING (true);
CREATE POLICY "item_options_write" ON public.item_options
  FOR ALL USING (
    EXISTS (
      SELECT 1 FROM public.menu_items mi
      JOIN public.restaurants r ON r.id = mi.restaurant_id
      WHERE mi.id = menu_item_id AND r.owner_id = auth.uid()
    )
    OR public.current_user_role() = 'admin'
  );

-- COURIERS: entregador vê/atualiza próprio cadastro (aprovação só admin)
CREATE POLICY "couriers_select_own_or_admin" ON public.couriers
  FOR SELECT USING (id = auth.uid() OR public.current_user_role() = 'admin');

CREATE POLICY "couriers_insert_own" ON public.couriers
  FOR INSERT WITH CHECK (id = auth.uid() AND is_approved = false);

CREATE POLICY "couriers_update_own" ON public.couriers
  FOR UPDATE USING (id = auth.uid() OR public.current_user_role() = 'admin');

-- COURIER_LOCATIONS: entregador atualiza a própria; cliente vê apenas do entregador do seu pedido ativo
CREATE POLICY "courier_locations_own_write" ON public.courier_locations
  FOR ALL USING (courier_id = auth.uid() OR public.current_user_role() = 'admin')
  WITH CHECK (courier_id = auth.uid() OR public.current_user_role() = 'admin');

CREATE POLICY "courier_locations_customer_active_order" ON public.courier_locations
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.orders o
      WHERE o.courier_id = courier_locations.courier_id
        AND o.customer_id = auth.uid()
        AND o.status IN ('paid', 'active')
    )
  );

-- ORDERS: cliente vê seus pedidos; restaurante vê da sua loja; entregador vê suas corridas; admin vê tudo
CREATE POLICY "orders_select_participants" ON public.orders
  FOR SELECT USING (
    customer_id = auth.uid()
    OR courier_id = auth.uid()
    OR EXISTS (SELECT 1 FROM public.restaurants r WHERE r.id = restaurant_id AND r.owner_id = auth.uid())
    OR public.current_user_role() = 'admin'
  );

CREATE POLICY "orders_insert_customer" ON public.orders
  FOR INSERT WITH CHECK (customer_id = auth.uid());

-- ORDER_ITEMS e ORDER_STATUS_HISTORY seguem permissão do pedido
CREATE POLICY "order_items_select_participants" ON public.order_items
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.orders o WHERE o.id = order_id AND (
        o.customer_id = auth.uid()
        OR o.courier_id = auth.uid()
        OR EXISTS (SELECT 1 FROM public.restaurants r WHERE r.id = o.restaurant_id AND r.owner_id = auth.uid())
        OR public.current_user_role() = 'admin'
      )
    )
  );

CREATE POLICY "order_status_history_select_participants" ON public.order_status_history
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.orders o WHERE o.id = order_id AND (
        o.customer_id = auth.uid()
        OR o.courier_id = auth.uid()
        OR EXISTS (SELECT 1 FROM public.restaurants r WHERE r.id = o.restaurant_id AND r.owner_id = auth.uid())
        OR public.current_user_role() = 'admin'
      )
    )
  );

-- DISPATCH_OFFERS: entregador vê apenas suas ofertas; admin vê tudo (escrita via servidor)
CREATE POLICY "dispatch_offers_select_own_or_admin" ON public.dispatch_offers
  FOR SELECT USING (courier_id = auth.uid() OR public.current_user_role() = 'admin');

-- PAYMENTS / LEDGER: leitura restrita aos envolvidos; escrita somente via servidor (service_role)
CREATE POLICY "payments_select_own_or_admin" ON public.payments
  FOR SELECT USING (
    EXISTS (SELECT 1 FROM public.orders o WHERE o.id = order_id AND o.customer_id = auth.uid())
    OR public.current_user_role() = 'admin'
  );

CREATE POLICY "ledger_select_own_or_admin" ON public.ledger_entries
  FOR SELECT USING (party_id = auth.uid() OR public.current_user_role() = 'admin');

-- REVIEWS
CREATE POLICY "reviews_public_read" ON public.reviews FOR SELECT USING (true);
CREATE POLICY "reviews_customer_insert" ON public.reviews
  FOR INSERT WITH CHECK (customer_id = auth.uid());

-- SETTINGS: leitura para autenticados; alteração apenas admin
CREATE POLICY "settings_read" ON public.settings FOR SELECT USING (auth.uid() IS NOT NULL);
CREATE POLICY "settings_admin_write" ON public.settings
  FOR ALL USING (public.current_user_role() = 'admin')
  WITH CHECK (public.current_user_role() = 'admin');
