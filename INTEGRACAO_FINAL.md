# Guia de Integração Final — TôComFome (Reserva - PR)

Quando for conectar os servidores reais e gerar os `.apk`s:

## 1. Supabase (Banco + Auth + Edge Functions)
1. Crie um projeto no Supabase e execute em ordem no SQL Editor:
   - `supabase/migrations/0001_extensions_and_enums.sql`
   - `supabase/migrations/0002_core_tables.sql`
   - `supabase/migrations/0003_rls_policies.sql`
   - `supabase/migrations/0004_dispatch_functions.sql`
2. Ative **Google Auth** e **Email/Password** em *Authentication -> Providers*.
3. Faça deploy das Edge Functions:
   - `supabase/functions/create-pix-payment`
   - `supabase/functions/mercadopago-webhook`
4. Configure os segredos no Supabase (`MERCADOPAGO_ACCESS_TOKEN`).

## 2. Worker de Despacho Automático (30s)
1. Suba a pasta `worker/` em uma VPS, Railway ou Fly.io.
2. Defina `NEXT_PUBLIC_SUPABASE_URL` e `SUPABASE_SERVICE_ROLE_KEY`.
3. Rode `npm install && npm start`.

## 3. Painéis Web (Restaurante `/restaurante` e Admin `/admin`)
1. Copie `.env.example` para `web/.env.local` e preencha `NEXT_PUBLIC_SUPABASE_URL`, `NEXT_PUBLIC_SUPABASE_ANON_KEY` e `NEXT_PUBLIC_MAPBOX_TOKEN`.
2. Rode localmente com `cd web && npm install && npm run dev` ou publique na Vercel.

## 4. APKs Android Nativos (Kotlin + Jetpack Compose — sem Expo)
Na pasta `android/` (com Gradle + Android SDK 35 instalados):
- App do Cliente: `./gradlew :app-cliente:assembleRelease` -> `tocomfome-cliente.apk`
- App do Entregador: `./gradlew :app-entregador:assembleRelease` -> `tocomfome-entregador.apk`
