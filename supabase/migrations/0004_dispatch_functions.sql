-- 0004_dispatch_functions.sql
-- Motor de despacho automático (PostGIS + ranking ponderado + aceite atômico).

CREATE OR REPLACE FUNCTION public.dispatch_order(p_order_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_order public.orders%ROWTYPE;
  v_rest_loc geography;
  v_settings public.settings%ROWTYPE;
  v_radius_km numeric;
  v_candidate record;
  v_offer_id uuid;
BEGIN
  SELECT * INTO v_order FROM public.orders WHERE id = p_order_id FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', false, 'reason', 'order_not_found');
  END IF;

  IF v_order.courier_id IS NOT NULL OR v_order.delivery_status = 'own_courier' THEN
    RETURN jsonb_build_object('ok', false, 'reason', 'already_assigned');
  END IF;

  IF EXISTS (SELECT 1 FROM public.dispatch_offers WHERE order_id = p_order_id AND status = 'pending') THEN
    RETURN jsonb_build_object('ok', false, 'reason', 'pending_offer_exists');
  END IF;

  SELECT location INTO v_rest_loc FROM public.restaurants WHERE id = v_order.restaurant_id;
  SELECT * INTO v_settings FROM public.settings WHERE id = 1;

  -- Tenta primeiro no raio padrão (5 km) e depois no raio de fallback (8 km)
  FOREACH v_radius_km IN ARRAY ARRAY[v_settings.dispatch_radius_km, v_settings.dispatch_fallback_radius_km]
  LOOP
    SELECT
      c.id AS courier_id,
      (ST_Distance(cl.location, v_rest_loc) / 1000.0) AS distance_km,
      (
        (v_settings.weight_distance * (1.0 / (1.0 + (ST_Distance(cl.location, v_rest_loc) / 1000.0)))) +
        (v_settings.weight_rating * (c.rating_avg / 5.0)) +
        (v_settings.weight_idle * LEAST(EXTRACT(EPOCH FROM (now() - COALESCE(c.last_order_at, now() - interval '2 hours'))) / 3600.0, 1.0))
      ) AS score
    INTO v_candidate
    FROM public.couriers c
    JOIN public.courier_locations cl ON cl.courier_id = c.id
    WHERE c.is_approved = true
      AND c.is_online = true
      AND cl.updated_at >= now() - interval '60 seconds'
      AND ST_DWithin(cl.location, v_rest_loc, v_radius_km * 1000)
      AND (
        SELECT count(*) FROM public.orders o2
        WHERE o2.courier_id = c.id AND o2.status IN ('paid', 'active')
      ) < v_settings.max_active_orders_per_courier
      AND NOT EXISTS (
        SELECT 1 FROM public.dispatch_offers doff
        WHERE doff.order_id = p_order_id AND doff.courier_id = c.id
      )
    ORDER BY score DESC
    LIMIT 1;

    IF FOUND THEN
      INSERT INTO public.dispatch_offers (order_id, courier_id, status, distance_km, score, expires_at)
      VALUES (
        p_order_id,
        v_candidate.courier_id,
        'pending',
        round(v_candidate.distance_km::numeric, 2),
        round(v_candidate.score::numeric, 4),
        now() + make_interval(secs => v_settings.offer_timeout_seconds)
      )
      RETURNING id INTO v_offer_id;

      UPDATE public.orders
      SET delivery_status = 'searching', updated_at = now()
      WHERE id = p_order_id;

      RETURN jsonb_build_object(
        'ok', true,
        'offer_id', v_offer_id,
        'courier_id', v_candidate.courier_id,
        'distance_km', round(v_candidate.distance_km::numeric, 2),
        'radius_used_km', v_radius_km
      );
    END IF;
  END LOOP;

  -- Esgotou todos os entregadores elegíveis nos dois raios
  UPDATE public.orders
  SET delivery_status = 'failed_dispatch', updated_at = now()
  WHERE id = p_order_id;

  INSERT INTO public.order_status_history (order_id, field_changed, old_value, new_value, reason)
  VALUES (p_order_id, 'delivery_status', v_order.delivery_status::text, 'failed_dispatch', 'Nenhum entregador disponível no raio');

  RETURN jsonb_build_object('ok', false, 'reason', 'failed_dispatch');
END;
$$;

-- Aceite atômico: garante que nunca dois entregadores aceitem o mesmo pedido
CREATE OR REPLACE FUNCTION public.accept_dispatch_offer(p_offer_id uuid, p_courier_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_offer public.dispatch_offers%ROWTYPE;
  v_updated integer;
BEGIN
  SELECT * INTO v_offer
  FROM public.dispatch_offers
  WHERE id = p_offer_id AND courier_id = p_courier_id
  FOR UPDATE;

  IF NOT FOUND OR v_offer.status <> 'pending' OR v_offer.expires_at < now() THEN
    RETURN jsonb_build_object('ok', false, 'reason', 'offer_expired_or_invalid');
  END IF;

  UPDATE public.orders
  SET courier_id = p_courier_id,
      delivery_status = 'courier_assigned',
      status = 'active',
      updated_at = now()
  WHERE id = v_offer.order_id AND courier_id IS NULL;

  GET DIAGNOSTICS v_updated = ROW_COUNT;
  IF v_updated = 0 THEN
    UPDATE public.dispatch_offers SET status = 'cancelled', responded_at = now() WHERE id = p_offer_id;
    RETURN jsonb_build_object('ok', false, 'reason', 'order_already_taken');
  END IF;

  UPDATE public.dispatch_offers
  SET status = 'accepted', responded_at = now()
  WHERE id = p_offer_id;

  UPDATE public.couriers SET last_order_at = now() WHERE id = p_courier_id;

  INSERT INTO public.order_status_history (order_id, changed_by, field_changed, old_value, new_value)
  VALUES (v_offer.order_id, p_courier_id, 'delivery_status', 'searching', 'courier_assigned');

  RETURN jsonb_build_object('ok', true, 'order_id', v_offer.order_id);
END;
$$;
